"""Conservative release scan of tracked worktree files and every Git revision.

Reports paths/signature names only, never matched credentials. This is a pattern
check, not proof that all sensitive information or every secret type is absent.
Run after staging the intended release so untracked release files are included.
"""
import argparse
import json
from pathlib import Path
import re
import subprocess

PATTERNS = {
    'Google API key': rb'AIza[0-9A-Za-z_-]{35}',
    'GitHub token': rb'gh[pousr]_[A-Za-z0-9]{30,255}',
    'GitHub fine-grained token': rb'github_pat_[A-Za-z0-9_]{40,255}',
    'OpenAI key': rb'sk-(?:proj-)?[A-Za-z0-9_-]{40,255}',
    'AWS access ID': rb'AKIA[0-9A-Z]{16}',
    'Private key block': rb'-----BEGIN (?:RSA |EC |OPENSSH )?PRIVATE KEY-----',
}


def git(*args):
    return subprocess.check_output(['git', *args])


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--output', default='artifacts/secret-scan.json')
    args = parser.parse_args()
    root = Path(git('rev-parse', '--show-toplevel').decode().strip())
    findings, blobs, revisions = [], set(), git('rev-list', '--all').decode().splitlines()
    files = git('ls-files', '-z').split(b'\0')
    for raw in files:
        if not raw:
            continue
        name = raw.decode('utf-8')
        path = root / name
        if path.is_file():
            content = path.read_bytes()
            for label, pattern in PATTERNS.items():
                if re.search(pattern, content):
                    findings.append({'revision': 'worktree', 'path': name, 'signature': label})
        if name == '.env' or (name.startswith('.env.') and name != '.env.example'):
            findings.append({'revision': 'worktree', 'path': name, 'signature': 'environment file tracked'})
    for revision in revisions:
        entries = git('ls-tree', '-r', '-z', revision).split(b'\0')
        for entry in entries:
            if not entry:
                continue
            metadata, raw_name = entry.split(b'\t', 1)
            _, kind, oid = metadata.split()
            if kind != b'blob' or oid in blobs:
                continue
            blobs.add(oid)
            content = git('cat-file', '-p', oid.decode())
            for label, pattern in PATTERNS.items():
                if re.search(pattern, content):
                    findings.append({'revision': revision, 'path': raw_name.decode('utf-8'), 'signature': label})
    result = {'status': 'PASS' if not findings else 'FAIL', 'trackedFiles': len([x for x in files if x]),
              'revisions': len(revisions), 'uniqueHistoricalBlobs': len(blobs), 'findings': findings,
              'limitation': 'Known signatures only; not a comprehensive secret or vulnerability audit.'}
    output = root / args.output
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(json.dumps(result, indent=2) + '\n', encoding='utf-8')
    print(json.dumps(result, indent=2))
    raise SystemExit(bool(findings))


if __name__ == '__main__':
    main()
