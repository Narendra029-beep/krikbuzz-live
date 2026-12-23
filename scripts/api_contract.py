"""Exercise the required real API contract without exposing returned access tokens.

Creates a disposable fan account and one prediction, with no administrator access.
Safe to rerun. Chat success/moderation tests require a configured real provider and
are opt-in via --with-ai; do not enable against a paid key without authorization.
"""
import argparse
from concurrent.futures import ThreadPoolExecutor
import json
from pathlib import Path
import secrets
import time
import urllib.error
import urllib.request
import uuid


class ContractSuite:
    def __init__(self, base):
        self.base, self.results = base.rstrip('/'), []
        self.token = None

    def request(self, path, method='GET', body=None, token=None):
        headers = {'Accept': 'application/json'}
        if body is not None:
            headers['Content-Type'] = 'application/json'
        if token:
            headers['Authorization'] = 'Bearer ' + token
        request = urllib.request.Request(self.base + path,
                    data=json.dumps(body).encode() if body is not None else None,
                    headers=headers, method=method)
        try:
            response = urllib.request.urlopen(request, timeout=20)
        except urllib.error.HTTPError as error:
            response = error
        with response:
            raw = response.read().decode()
            try:
                return response.status, json.loads(raw) if raw else None
            except json.JSONDecodeError:
                raise AssertionError('Expected JSON response from ' + method + ' ' + path)

    def case(self, name, callback):
        start = time.monotonic()
        try:
            detail = callback()
            result = {'name': name, 'status': 'PASS', 'detail': detail}
        except Exception as error:
            result = {'name': name, 'status': 'FAIL', 'detail': str(error)}
        result['milliseconds'] = round((time.monotonic() - start) * 1000, 2)
        self.results.append(result)
        print(result['status'] + ': ' + name)

    @staticmethod
    def expect(actual, allowed):
        if actual not in allowed:
            raise AssertionError(f'HTTP {actual}; expected one of {allowed}')

    def health(self):
        status, body = self.request('/api/health')
        assert status == 200 and body == {'status': 'ok'}, 'Health contract mismatch'

    def matches(self):
        status, body = self.request('/api/matches')
        assert status == 200 and isinstance(body, list)
        assert any(match['id'] == 'demo' for match in body), 'Permanent demo match absent'

    def replay(self):
        status, body = self.request('/api/matches/demo/balls?since=0')
        assert status == 200 and isinstance(body['balls'], list)
        sequences = [ball['seq'] for ball in body['balls']]
        assert sequences, 'No persisted balls available; wait for automatic simulator'
        assert sequences == list(range(1, max(sequences) + 1)), 'Stored replay has gaps/truncation'
        midpoint = sequences[len(sequences) // 2]
        status, tail = self.request('/api/matches/demo/balls?since=' + str(midpoint))
        assert status == 200
        values = [ball['seq'] for ball in tail['balls']]
        assert values == list(range(midpoint + 1, max(values, default=midpoint) + 1))
        return {'committedBalls': len(sequences), 'highestSeq': max(sequences)}

    def signup(self):
        self.email = 'contract-' + uuid.uuid4().hex[:16] + '@example.com'
        self.password = secrets.token_urlsafe(22) + '!Aa9'
        status, body = self.request('/api/auth/signup', 'POST',
                                   {'email': self.email, 'password': self.password,
                                    'name': 'Contract evaluator'})
        self.expect(status, [200, 201])
        assert body['token'] and body['user']['role'] == 'fan', 'Signup allowed role escalation'
        assert body['user']['email'] == self.email
        assert 'password' not in json.dumps(body).lower(), 'Password material leaked in auth response'
        self.token = body['token']

    def role_escalation(self):
        status, body = self.request('/api/auth/signup', 'POST',
                                   {'email': 'role-' + self.email, 'password': self.password,
                                    'name': 'Role escalation probe', 'role': 'admin'})
        # Rejecting undocumented fields and ignoring supplied roles are both safe.
        self.expect(status, [400, 200, 201])
        if status != 400:
            assert body['user']['role'] == 'fan', 'Public signup permitted administrator role'

    def duplicate_signup(self):
        status, _ = self.request('/api/auth/signup', 'POST',
                                 {'email': self.email.upper(), 'password': self.password,
                                  'name': 'Duplicate'})
        self.expect(status, [409])

    def login(self):
        status, body = self.request('/api/auth/login', 'POST',
                                   {'email': self.email, 'password': self.password})
        assert status == 200 and body['token'] and body['user']['role'] == 'fan'
        self.token = body['token']

    def wrong_password(self):
        status, _ = self.request('/api/auth/login', 'POST',
                                 {'email': self.email, 'password': 'InvalidPassword!9'})
        self.expect(status, [401])

    def authorization(self):
        for path, body in [('/api/matches/demo/predictions', {'innings': 1, 'over': 20, 'bucket': '6-10'}),
                           ('/api/matches/demo/chat', {'text': 'Great delivery!'})]:
            status, _ = self.request(path, 'POST', body)
            self.expect(status, [401])
        status, _ = self.request('/api/matches/demo/simulate', 'POST', {}, self.token)
        self.expect(status, [403])
        status, _ = self.request('/api/matches/demo/simulate', 'POST', {})
        self.expect(status, [401])
        status, _ = self.request('/api/matches/demo/predictions', 'POST',
                                {'innings': 1, 'over': 20, 'bucket': '6-10'}, 'invalid-token')
        self.expect(status, [401])

    def leaderboard(self):
        status, body = self.request('/api/matches/demo/leaderboard')
        assert status == 200 and isinstance(body, (list, dict))

    def validation(self):
        status, _ = self.request('/api/matches/demo/predictions', 'POST',
                                 {'innings': 1, 'over': 4, 'bucket': '999'}, self.token)
        self.expect(status, [400])
        for text in ['', 'x' * 10001]:
            status, _ = self.request('/api/matches/demo/chat', 'POST', {'text': text}, self.token)
            self.expect(status, [400])

    def concurrent_prediction(self):
        status, match = self.request('/api/matches/demo')
        assert status == 200
        eligible = match.get('eligiblePrediction')
        if not eligible:
            raise AssertionError('Snapshot does not identify an eligible prediction over')
        body = {**eligible, 'bucket': '6-10'}
        with ThreadPoolExecutor(max_workers=8) as executor:
            responses = list(executor.map(lambda _: self.request('/api/matches/demo/predictions',
                                  'POST', body, self.token)[0], range(8)))
        assert sum(status in (200, 201) for status in responses) == 1, str(responses)
        assert sum(status == 409 for status in responses) == 7, str(responses)
        return {'concurrentRequests': 8, 'accepted': 1, 'conflicts': 7}

    def ask(self):
        status, body = self.request('/api/matches/demo/ask', 'POST', {'question': 'What is the current score?'})
        assert status == 200 and isinstance(body['answer'], str) and body['answer']

    def unknown_match(self):
        status, _ = self.request('/api/matches/does-not-exist/balls?since=0')
        self.expect(status, [404])

    def moderated_chat(self):
        status, _ = self.request('/api/matches/demo/chat', 'POST',
                                 {'text': 'An excellent cricket match!'}, self.token)
        self.expect(status, [200, 201])


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--base', default='http://localhost:8080')
    parser.add_argument('--with-ai', action='store_true')
    parser.add_argument('--output', default='artifacts/api-contract.json')
    args = parser.parse_args()
    suite = ContractSuite(args.base)
    for name in ['health', 'matches', 'replay', 'signup', 'role_escalation', 'duplicate_signup', 'login', 'wrong_password',
                 'authorization', 'leaderboard', 'validation', 'concurrent_prediction', 'ask', 'unknown_match']:
        suite.case(name, getattr(suite, name))
    if args.with_ai:
        suite.case('moderated_chat', suite.moderated_chat)
    else:
        suite.results.append({'name': 'moderated_chat', 'status': 'BLOCKED',
                              'detail': 'Opt-in real AI provider verification not requested'})
    report = {'baseUrl': args.base, 'results': suite.results,
              'passed': sum(result['status'] == 'PASS' for result in suite.results),
              'failed': sum(result['status'] == 'FAIL' for result in suite.results),
              'blocked': sum(result['status'] == 'BLOCKED' for result in suite.results)}
    Path(args.output).parent.mkdir(parents=True, exist_ok=True)
    Path(args.output).write_text(json.dumps(report, indent=2), encoding='utf-8')
    print(json.dumps(report, indent=2))
    raise SystemExit(1 if report['failed'] else 0)
