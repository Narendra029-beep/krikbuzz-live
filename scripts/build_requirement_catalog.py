"""Trace every bulleted request item without treating source presence as a test pass.

The curated FINAL_REQUIREMENTS_CHECKLIST.md and TEST_REPORT.md contain actual
evidence. This conservative source inventory deliberately leaves unverified
individual items PARTIAL, even if their broader area has passing tests.
"""
import argparse
import csv
from pathlib import Path
import re

SOURCES = {
    1: 'PROJECT_STATUS.md; TASKS.md; DECISIONS.md',
    2: 'frontend/src/App.tsx; backend/src/main/java/com/krikbuzz/live/Api.java',
    3: 'backend/pom.xml; frontend/package-lock.json; compose.yaml',
    4: 'backend/src/main/java/com/krikbuzz/live/Api.java; Auth.java; LiveSocket.java; API_CONTRACT.md',
    5: 'backend/src/main/java/com/krikbuzz/live/Auth.java; Security.java',
    6: 'backend/src/main/java/com/krikbuzz/live/Cricket.java; MatchService.java',
    7: 'backend/src/main/java/com/krikbuzz/live/LiveSocket.java; RedisRelay.java; frontend/src/live.ts',
    8: 'backend/src/main/java/com/krikbuzz/live/FanService.java; MatchService.java',
    9: 'backend/src/main/java/com/krikbuzz/live/FanService.java; AiService.java; RateLimiter.java',
    10: 'backend/src/main/java/com/krikbuzz/live/AiService.java; GeminiProvider.java',
    11: 'backend/src/main/java/com/krikbuzz/live/AiService.java; AiProvider.java',
    12: 'compose.scale.yaml; backend/src/main/java/com/krikbuzz/live/MatchService.java; RedisRelay.java',
    13: 'backend/src/main/java/com/krikbuzz/live/InningsSummaryWorker.java; MatchService.java',
    14: 'backend/src/main/java/com/krikbuzz/live/PushNotifications.java; frontend/public/sw.js; frontend/src/App.tsx',
    15: 'frontend/src/App.tsx; styles.css; public/icon.svg',
    16: 'backend/src/main/resources/db/migration/; DATABASE.md',
    17: 'backend/src/main/java/com/krikbuzz/live/Security.java; SECURITY.md; scripts/scan_secrets.py',
    18: 'backend/src/test/; frontend/src/*.test.*; frontend/e2e/; scripts/ws_load.py',
    19: 'compose.yaml; compose.production.yaml; infra/Caddyfile; DEPLOYMENT.md',
    20: '.github/workflows/ci.yml; scripts/register-verification.ps1; SUBMISSION.md',
    21: 'README.md; ARCHITECTURE.md; API_CONTRACT.md; DATABASE.md; DEPLOYMENT.md; AI_USAGE_LOG.md; SUBMISSION.md',
    22: 'WALKTHROUGH.md; CODE_WALKTHROUGH.md; INTERVIEW_PREPARATION.md',
    23: 'FINAL_REQUIREMENTS_CHECKLIST.md',
    24: 'PROJECT_STATUS.md; TASKS.md; git log',
    25: 'TEST_REPORT.md; FINAL_REQUIREMENTS_CHECKLIST.md',
    26: 'SUBMISSION.md; TEST_REPORT.md; DEPLOYMENT.md',
    27: 'PROJECT_STATUS.md; README.md',
}

TESTS = {
    5: 'ApiIntegrationTest; PostgresIntegrationTest; scripts/api_contract.py',
    6: 'CricketTest; ApiIntegrationTest; PostgresIntegrationTest',
    7: 'frontend/src/live.test.ts; scripts/ws_load.py',
    8: 'CricketTest; ApiIntegrationTest; scripts/api_contract.py',
    9: 'AiServiceTest; ApiIntegrationTest; scripts/api_contract.py',
    10: 'AiServiceTest; actual provider blocked',
    11: 'AiServiceTest; scripts/api_contract.py; actual provider blocked',
    12: 'scripts/ws_load.py --ws-bases; restart checks',
    13: 'InningsSummaryWorkerTest; actual provider blocked',
    14: 'PushNotificationsTest; frontend/e2e/; actual push/voice device checks pending',
    15: 'frontend/src/App.test.tsx; frontend/e2e/',
    17: 'ApiIntegrationTest; PushNotificationsTest; scripts/scan_secrets.py; dependency audits',
}


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--spec', default='docs/REQUEST_SPECIFICATION.txt')
    parser.add_argument('--output', default='REQUIREMENTS_AUDIT.csv')
    args = parser.parse_args()
    lines = Path(args.spec).read_text(encoding='utf-8-sig').splitlines()
    section, title, counters, rows = 0, '', {}, []
    for index, line in enumerate(lines):
        heading = re.match(r'^(\d+)\. ([A-Z].*)$', line)
        if heading and int(heading[1]) <= 27:
            section, title = int(heading[1]), heading[2]
        if not line.startswith('- ') or not section:
            continue
        item = line[2:].strip()
        cursor = index + 1
        while cursor < len(lines) and lines[cursor].strip() and not lines[cursor].startswith('- ') and not lines[cursor].startswith('='):
            item += ' ' + lines[cursor].strip()
            cursor += 1
        counters[section] = counters.get(section, 0) + 1
        status = 'PARTIAL'
        limitation = 'Individual requirement is not separately certified; inspect curated evidence and limitations.'
        remaining = 'Verify this exact requirement against actual evidence before marking PASS.'
        if section in (10, 11, 13) and any(term in item.lower() for term in ('model', 'llm', 'provider', 'ai-generated', 'ai innings')):
            status, limitation = 'BLOCKED', 'Real Gemini credentials and permitted quota not supplied; constrained provider paths implemented.'
            remaining = 'Configure authorized provider and execute bounded real-model verification.'
        if section in (19, 26) and any(term in item.lower() for term in ('public', 'https', 'hosting', 'incognito', 'production hosting', 'live deployment')):
            status, limitation = 'BLOCKED', 'No authorized public hosting account/domain supplied.'
            remaining = 'Provision authorized host, deploy and verify real HTTPS/WSS.'
        rows.append({
            'requirement_id': f'R{section:02d}-{counters[section]:03d}',
            'section': title, 'spec_line': index + 1, 'requirement': item,
            'status': status, 'relevant_sources': SOURCES.get(section, 'PROJECT_STATUS.md'),
            'automated_tests': TESTS.get(section, 'See TEST_REPORT.md and curated requirement matrix'),
            'actual_verification_evidence': 'FINAL_REQUIREMENTS_CHECKLIST.md; TEST_REPORT.md; artifacts/',
            'known_limitations': limitation, 'remaining_work': remaining,
        })
    with Path(args.output).open('w', encoding='utf-8', newline='') as stream:
        writer = csv.DictWriter(stream, fieldnames=list(rows[0]))
        writer.writeheader()
        writer.writerows(rows)
    print(f'Cataloged {len(rows)} original bullet items across {len(counters)} sections; no inferred PASS claims.')


if __name__ == '__main__':
    main()
