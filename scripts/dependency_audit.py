"""Query OSV for actual resolved Maven runtime dependencies.

Generate input from backend/:
  ./mvnw -B dependency:list -DincludeScope=runtime -DoutputFile=../artifacts/maven-dependencies.txt
Then run from the repository root:
  python scripts/dependency_audit.py
This reports known advisory IDs; it does not claim absence of unknown flaws.
"""
import argparse
from datetime import datetime, timezone
import json
from pathlib import Path
import re
import urllib.request


def dependencies(path):
    found = set()
    ansi = re.compile(r'\x1b\[[0-9;]*m')
    for raw in Path(path).read_text(encoding='utf-8', errors='replace').splitlines():
        line = ansi.sub('', raw).strip()
        if line.startswith('[INFO]'):
            line = line[6:].strip()
        parts = line.split()[0].split(':') if line else []
        if len(parts) not in (5, 6) or parts[-1] not in ('compile', 'runtime', 'provided', 'system', 'test'):
            continue
        group, artifact, version = parts[0], parts[1], parts[-2]
        found.add((group + ':' + artifact, version))
    if not found:
        raise ValueError('No Maven dependency coordinates parsed; do not treat this as a clean audit')
    return sorted(found)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--input', default='artifacts/maven-dependencies.txt')
    parser.add_argument('--output', default='artifacts/backend-dependency-audit.json')
    args = parser.parse_args()
    report = {'observedAt': datetime.now(timezone.utc).isoformat(), 'source': 'https://api.osv.dev/v1/querybatch',
              'scope': 'Resolved Maven runtime and compile dependencies', 'input': args.input}
    try:
        packages = dependencies(args.input)
        queries = [{'package': {'ecosystem': 'Maven', 'name': name}, 'version': version}
                   for name, version in packages]
        results = []
        for start in range(0, len(queries), 100):
            body = json.dumps({'queries': queries[start:start + 100]}).encode()
            request = urllib.request.Request('https://api.osv.dev/v1/querybatch', data=body,
                       headers={'Content-Type': 'application/json', 'User-Agent': 'Krikbuzz dependency verification'}, method='POST')
            with urllib.request.urlopen(request, timeout=45) as response:
                results.extend(json.load(response)['results'])
        if len(results) != len(packages):
            raise ValueError('OSV response count differs from the submitted package count')
        advisories = [{'package': name, 'version': version, 'advisories': [item['id'] for item in result.get('vulns', [])]}
                      for (name, version), result in zip(packages, results) if result.get('vulns')]
        report.update(status='REVIEW_REQUIRED' if advisories else 'PASS', packagesChecked=len(packages),
                      vulnerablePackages=len(advisories), findings=advisories,
                      limitation='Matches known OSV advisories at scan time; manual reachability review and updates may still be required.')
        code = 1 if advisories else 0
    except Exception as error:
        report.update(status='BLOCKED', error=type(error).__name__ + ': ' + str(error))
        code = 2
    Path(args.output).parent.mkdir(parents=True, exist_ok=True)
    Path(args.output).write_text(json.dumps(report, indent=2), encoding='utf-8')
    print(json.dumps(report, indent=2))
    raise SystemExit(code)
