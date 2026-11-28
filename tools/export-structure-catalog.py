#!/usr/bin/env python3
"""Export structure coverage, preserving catalog IDs and source references."""
from pathlib import Path
import json

root = Path(__file__).resolve().parents[1]
resources = root / 'app/src/main/resources/ua/naochno/app'
catalog = json.loads((resources / 'naochno_chemistry.json').read_text())['substances']
molecules = json.loads((resources / 'molecular_structures.json').read_text())['structures']
crystals = json.loads((resources / 'crystal_structures.json').read_text())['structures']
ions = json.loads((resources / 'ionic_schemes.json').read_text())['structures']
rows = []
for entry in catalog:
    ident = entry['id']
    source = molecules.get(ident)
    crystal = crystals.get(ident)
    ion = ions.get(ident)
    rows.append({'id': ident, 'formula': entry['formula'], 'name_uk': entry['name_uk'],
                 'atoms': entry['atoms'], 'structure': 'molecule' if source else 'crystal' if crystal else 'ionic_scheme' if ion else 'missing',
                 'source': source['source']['url'] if source else crystal['url'] if crystal else None,
                 'ion_sources': sorted({c['source'] for c in ion['components'] if c.get('source')}) if ion and not source and not crystal else []})
result = {'total': len(rows), 'molecules': sum(r['structure'] == 'molecule' for r in rows),
          'crystals': sum(r['structure'] == 'crystal' for r in rows),
          'ionic_schemes': sum(r['structure'] == 'ionic_scheme' for r in rows),
          'missing': sum(r['structure'] == 'missing' for r in rows), 'substances': rows}
output = root / 'tools/structure-catalog.json'
output.write_text(json.dumps(result, ensure_ascii=False, indent=2) + '\n')
print(f"Exported {len(rows)} substances: {result['molecules']} molecules, {result['crystals']} crystals, {result['ionic_schemes']} ionic schemes, {result['missing']} missing")
