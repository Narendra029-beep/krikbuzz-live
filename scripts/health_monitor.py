"""Log health and simulator progress without sending external messages or secrets.

Example: python scripts/health_monitor.py --base https://your-domain --interval 10
Exit nonzero after the first failed sample with --once (useful for cron/monitoring).
"""
import argparse
from datetime import datetime, timezone
import json
import time
import urllib.request


def sample(base, stale_after):
    with urllib.request.urlopen(base + '/api/health', timeout=5) as response:
        assert json.load(response) == {'status': 'ok'}, 'Unexpected health contract'
    with urllib.request.urlopen(base + '/api/matches', timeout=5) as response:
        match = next(item for item in json.load(response) if item['id'] == 'demo')
    stamp = datetime.fromisoformat(str(match['timestamp']).replace('Z', '+00:00'))
    age = (datetime.now(timezone.utc) - stamp).total_seconds()
    if age < -5 or age > stale_after:
        raise RuntimeError(f'Simulator timestamp age {age:.1f}s is outside healthy bounds')
    return {'status': 'ok', 'seq': match['seq'], 'lastDeliveryAgeSeconds': round(age, 2)}


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--base', default='http://localhost:8080')
    parser.add_argument('--interval', type=float, default=10)
    parser.add_argument('--stale-after', type=float, default=15)
    parser.add_argument('--once', action='store_true')
    args = parser.parse_args()
    while True:
        try:
            result = sample(args.base.rstrip('/'), args.stale_after)
            code = 0
        except Exception as error:
            result, code = {'status': 'degraded', 'reason': str(error)}, 1
        result['observedAt'] = datetime.now(timezone.utc).isoformat()
        print(json.dumps(result), flush=True)
        if args.once:
            raise SystemExit(code)
        time.sleep(max(1, args.interval))
