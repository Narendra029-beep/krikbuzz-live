"""Native RFC6455 load/replay verification using only Python 3.11+ standard library.

Run against your own application only:
  python scripts/ws_load.py --base http://localhost:8080 --clients 50 --duration 120
The report compares every client with the committed REST ball history and exits
nonzero on missing, duplicate, unordered, or >1-second live delivery observations.
Latency uses the server delivery timestamp and requires synchronized clocks.
"""
import argparse
import asyncio
import base64
import hashlib
import json
import os
from pathlib import Path
import ssl
import statistics
import struct
import time
import urllib.request
from datetime import datetime
from urllib.parse import urlparse, urlencode


def get_json(url):
    with urllib.request.urlopen(url, timeout=15) as response:
        return json.load(response)


class NativeWebSocket:
    def __init__(self, reader, writer):
        self.reader, self.writer = reader, writer
        self.fragment = bytearray()

    @classmethod
    async def connect(cls, url):
        parsed = urlparse(url)
        tls = ssl.create_default_context() if parsed.scheme == 'wss' else None
        port = parsed.port or (443 if tls else 80)
        reader, writer = await asyncio.wait_for(asyncio.open_connection(
            parsed.hostname, port, ssl=tls), 10)
        key = base64.b64encode(os.urandom(16)).decode()
        path = parsed.path + ('?' + parsed.query if parsed.query else '')
        host = parsed.hostname + (':' + str(parsed.port) if parsed.port else '')
        request = (f'GET {path} HTTP/1.1\r\nHost: {host}\r\nUpgrade: websocket\r\n'
                   f'Connection: Upgrade\r\nSec-WebSocket-Key: {key}\r\n'
                   'Sec-WebSocket-Version: 13\r\n\r\n')
        writer.write(request.encode())
        await writer.drain()
        header = await asyncio.wait_for(reader.readuntil(b'\r\n\r\n'), 10)
        lines = header.decode().split('\r\n')
        expected = base64.b64encode(hashlib.sha1(
            (key + '258EAFA5-E914-47DA-95CA-C5AB0DC85B11').encode()).digest()).decode()
        headers = dict(line.split(':', 1) for line in lines[1:] if ':' in line)
        headers = {key.lower(): value.strip() for key, value in headers.items()}
        if ' 101 ' not in lines[0] or headers.get('sec-websocket-accept') != expected:
            writer.close()
            raise RuntimeError('WebSocket handshake rejected: ' + lines[0])
        return cls(reader, writer)

    async def send(self, opcode, payload=b''):
        mask = os.urandom(4)
        length = len(payload)
        if length < 126:
            header = bytes([0x80 | opcode, 0x80 | length])
        elif length < 65536:
            header = bytes([0x80 | opcode, 0xFE]) + struct.pack('!H', length)
        else:
            header = bytes([0x80 | opcode, 0xFF]) + struct.pack('!Q', length)
        body = bytes(value ^ mask[index % 4] for index, value in enumerate(payload))
        self.writer.write(header + mask + body)
        await self.writer.drain()

    async def receive(self):
        while True:
            first, second = await self.reader.readexactly(2)
            opcode, final = first & 15, first & 128
            length, masked = second & 127, second & 128
            if length == 126:
                length = struct.unpack('!H', await self.reader.readexactly(2))[0]
            elif length == 127:
                length = struct.unpack('!Q', await self.reader.readexactly(8))[0]
            if length > 16 * 1024 * 1024:
                raise RuntimeError('WebSocket frame exceeds 16MiB safety bound')
            mask = await self.reader.readexactly(4) if masked else None
            payload = await self.reader.readexactly(length)
            if mask:
                payload = bytes(value ^ mask[index % 4] for index, value in enumerate(payload))
            if opcode == 8:
                raise ConnectionError('Server closed WebSocket')
            if opcode == 9:
                await self.send(10, payload)
                continue
            if opcode == 10:
                continue
            if opcode in (0, 1):
                self.fragment.extend(payload)
                if final:
                    result = bytes(self.fragment).decode()
                    self.fragment.clear()
                    return json.loads(result)

    async def close(self):
        pending = getattr(self, 'pending_read', None)
        if pending:
            pending.cancel()
        try:
            await self.send(8, struct.pack('!H', 1000))
        except (OSError, ConnectionError):
            pass
        self.writer.close()
        try:
            await asyncio.wait_for(self.writer.wait_closed(), 2)
        except (OSError, asyncio.TimeoutError):
            pass


def quantile(values, fraction):
    if not values:
        return None
    ordered = sorted(values)
    return round(ordered[min(len(ordered) - 1, int((len(ordered) - 1) * fraction))], 2)


async def run(args):
    base = args.base.rstrip('/')
    source_bases = args.ws_bases.split(',') if args.ws_bases else [base]
    ws_bases = [value.strip().rstrip('/').replace('https://', 'wss://', 1).replace('http://', 'ws://', 1)
                for value in source_bases]
    matches = await asyncio.to_thread(get_json, base + '/api/matches')
    watermark = int(next(match['seq'] for match in matches if match['id'] == 'demo'))
    start_clock, started_at = time.monotonic(), datetime.now().astimezone().isoformat()
    stop = asyncio.Event()
    ready = [asyncio.Event() for _ in range(args.clients)]
    observations = [dict(sequences=[], last=watermark, duplicate=0, unordered=0,
                         reconnects=0, errors=[], live_latency_ms=[]) for _ in range(args.clients)]

    async def client(index):
        data = observations[index]
        seen, reconnected = set(), False
        while not stop.is_set():
            socket = None
            try:
                replay_watermark = watermark
                if reconnected or data['errors']:
                    history = await asyncio.to_thread(get_json, base + '/api/matches/demo/balls?since=' + str(data['last']))
                    replay_watermark = max((int(ball['seq']) for ball in history['balls']), default=data['last'])
                query = urlencode({'matchId': 'demo', 'since': data['last']})
                ws_base = ws_bases[(index + data['reconnects']) % len(ws_bases)]
                socket = await NativeWebSocket.connect(ws_base + '/ws?' + query)
                socket.replay_watermark = replay_watermark
                ready[index].set()
                while not stop.is_set():
                    if (index < args.reconnect_clients and not reconnected
                            and time.monotonic() - start_clock > args.duration * 0.4):
                        reconnected = True
                        data['reconnects'] += 1
                        await socket.close()
                        socket = None
                        await asyncio.sleep(2)
                        break
                    # Shield the read so a timeout never discards half a frame.
                    if not hasattr(socket, 'pending_read'):
                        socket.pending_read = asyncio.create_task(socket.receive())
                    done, _ = await asyncio.wait([socket.pending_read], timeout=0.2)
                    if not done:
                        continue
                    message = socket.pending_read.result()
                    del socket.pending_read
                    if message.get('type') != 'ball':
                        continue
                    seq = int(message['seq'])
                    if seq in seen:
                        data['duplicate'] += 1
                    elif seq != data['last'] + 1:
                        data['unordered'] += 1
                    seen.add(seq)
                    data['sequences'].append(seq)
                    data['last'] = max(data['last'], seq)
                    delivery = message.get('ball', message)
                    stamp = delivery.get('timestamp', delivery.get('createdAt', delivery.get('occurredAt')))
                    if stamp:
                        committed_at = datetime.fromisoformat(str(stamp).replace('Z', '+00:00')).timestamp()
                        age_ms = (time.time() - committed_at) * 1000 - args.clock_offset_ms
                        # Replayed balls are intentionally older than live delivery SLA.
                        # For each session, classify history by handshake-time watermark below.
                        if seq > getattr(socket, 'replay_watermark', watermark):
                            data['live_latency_ms'].append(age_ms)
            except Exception as error:
                if not stop.is_set():
                    data['errors'].append(type(error).__name__ + ': ' + str(error))
                    await asyncio.sleep(0.5)
            finally:
                if socket:
                    pending = getattr(socket, 'pending_read', None)
                    if pending:
                        pending.cancel()
                    await socket.close()

    tasks = [asyncio.create_task(client(index)) for index in range(args.clients)]
    expected, end_seq, startup_error = [], watermark, None
    try:
        await asyncio.wait_for(asyncio.gather(*(event.wait() for event in ready)), 30)
        # Start timing only after all clients have connected.
        await asyncio.sleep(args.duration)
        end_balls = (await asyncio.to_thread(get_json,
                     base + '/api/matches/demo/balls?since=' + str(watermark)))['balls']
        expected = sorted(int(ball['seq']) for ball in end_balls)
        end_seq = max(expected, default=watermark)
        deadline = time.monotonic() + 5
        while time.monotonic() < deadline and any(item['last'] < end_seq for item in observations):
            await asyncio.sleep(0.1)
    except Exception as error:
        startup_error = type(error).__name__ + ': ' + str(error)
    finally:
        stop.set()
        await asyncio.gather(*tasks, return_exceptions=True)
    expected_set = set(expected)
    latency = [value for data in observations for value in data['live_latency_ms']]
    missing = sum(len(expected_set - set(data['sequences'])) for data in observations)
    duplicates = sum(data['duplicate'] for data in observations)
    unordered = sum(data['unordered'] for data in observations)
    connection_errors = sum(len(data['errors']) for data in observations)
    stamps = [datetime.fromisoformat(str(ball['timestamp']).replace('Z', '+00:00')).timestamp()
              for ball in end_balls if ball.get('timestamp')] if not startup_error else []
    intervals = [(right - left) * 1000 for left, right in zip(stamps, stamps[1:])]
    report = dict(startedAt=started_at, baseUrl=base, websocketBases=ws_bases, clients=args.clients,
                  requestedDurationSeconds=args.duration,
                  elapsedSeconds=round(time.monotonic() - start_clock, 2),
                  startSeq=watermark, endSeq=end_seq,
                  committedDeliveries=len(expected), expectedDeliveries=len(expected) * args.clients,
                  observedDeliveries=sum(len(expected_set & set(data['sequences'])) for data in observations),
                  missingDeliveries=missing, duplicateDeliveries=duplicates,
                  outOfOrderDeliveries=unordered, connectionErrors=connection_errors,
                  plannedReconnections=sum(data['reconnects'] for data in observations),
                  startupError=startup_error,
                  generationInterval=dict(samples=len(intervals),
                         medianMs=quantile(intervals, .5), maximumMs=round(max(intervals), 2) if intervals else None),
                  latency=dict(samples=len(latency), medianMs=round(statistics.median(latency), 2) if latency else None,
                               p95Ms=quantile(latency, .95), p99Ms=quantile(latency, .99),
                               maximumMs=round(max(latency), 2) if latency else None,
                               clockOffsetMs=args.clock_offset_ms,
                               note='Timestamp-to-client receipt. Synchronize client/server clocks; replay excluded.'),
                  errors=[dict(client=index, errors=data['errors']) for index, data in enumerate(observations)
                          if data['errors']])
    report['passed'] = bool(expected) and not (missing or duplicates or unordered or connection_errors or startup_error)
    # No invented latency pass when the server omitted timestamps.
    report['liveLatencyPassed'] = bool(latency) and min(latency) >= -50 and max(latency) <= 1000
    Path(args.output).parent.mkdir(parents=True, exist_ok=True)
    Path(args.output).write_text(json.dumps(report, indent=2), encoding='utf-8')
    print(json.dumps(report, indent=2))
    return 0 if report['passed'] and report['liveLatencyPassed'] else 1


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--base', default='http://localhost:8080')
    parser.add_argument('--clients', type=int, default=50)
    parser.add_argument('--ws-bases', help='Comma-separated own backend URLs for cross-instance subscriptions/reconnect')
    parser.add_argument('--duration', type=float, default=120)
    parser.add_argument('--reconnect-clients', type=int, default=5)
    parser.add_argument('--clock-offset-ms', type=float, default=0)
    parser.add_argument('--output', default='artifacts/ws-load.json')
    args = parser.parse_args()
    if args.clients < 1 or args.duration < 5 or not 0 <= args.reconnect_clients <= args.clients:
        parser.error('clients>=1, duration>=5 and 0<=reconnect-clients<=clients required')
    raise SystemExit(asyncio.run(run(args)))
