"""Export current Surefire results without logs, tokens or request bodies."""
import json
from pathlib import Path
import xml.etree.ElementTree as ET

root = Path(__file__).resolve().parent.parent
suites = []
for path in sorted((root / 'backend/target/surefire-reports').glob('TEST-*.xml')):
    suite = ET.parse(path).getroot()
    suites.append({key: suite.get(key) for key in
                   ('name', 'tests', 'failures', 'errors', 'skipped', 'time', 'timestamp')})
totals = {key: sum(int(suite[key] or 0) for suite in suites)
          for key in ('tests', 'failures', 'errors', 'skipped')}
result = {'status': 'PASS' if suites and not totals['failures'] and not totals['errors'] else 'FAIL',
          'scope': 'Latest result per suite; full suite plus targeted regression, not double-counted.',
          'totals': totals, 'suites': suites}
output = root / 'artifacts/backend-test-summary.json'
output.parent.mkdir(parents=True, exist_ok=True)
output.write_text(json.dumps(result, indent=2) + '\n', encoding='utf-8')
print(json.dumps(result, indent=2))
