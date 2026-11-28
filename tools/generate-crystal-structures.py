#!/usr/bin/env python3
"""Fetch reviewed COD crystal cells (requires gemmi and requests)."""
import json
from concurrent.futures import ThreadPoolExecutor
from time import sleep
from collections import Counter
from pathlib import Path
import gemmi, requests

ENTRIES={'NaCl':'1000041','MgO':'1000053','CaO':'1000044','Fe2O3':'2101167','Fe3O4':'1011032','CuO':'1011148','ZnO':'1011258','CaCO3':'1010928','FeS2':'5000115','CaCl2':'1011280','ZnS':'1100043','CaS':'1011236','Al2O3':'1000017'}
ENTRIES.update({'C': '1000065', 'Na': '9008545', 'Mg': '9008506', 'Al': '9008460', 'Cu': '5000216', 'Ca': '9008464', 'Zn': '9008522', 'Ag': '1100136', 'Na2O': '1010876', 'FeO': '1011169', 'Cu2O': '1000063', 'Ag2O': '1010486', 'NaOH': '2310820', 'Mg(OH)2': '1000054', 'Al(OH)3': '1000061', 'Cu(OH)2': '9007849', 'Ca(OH)2': '1000045', 'Zn(OH)2': '9015545', 'MgCl2': '1534338', 'AlCl3': '1010563', 'FeCl2': '9009128', 'FeCl3': '1535681', 'CuCl': '1010991', 'CuCl2': '1539945', 'ZnCl2': '1528212', 'AgCl': '9008597', 'Na2S': '1011374', 'MgS': '9008672', 'FeS': '1009043', 'CuS': '1010920', 'Ag2S': '1544685'})
ENTRIES.update({'MgH2': '4124639', 'AlH3': '4307206', 'CaH2': '4103660', 'NaAlH4': '1533929', 'AlN': '1010514', 'Fe4N': '9004225', 'Cu3N': '1010167', 'CaC2': '1540818', 'Fe3C': '1008725'})
ENTRIES.update({'FeSO4': '2216658', 'Na2SO4': '1010522', 'CuSO4': '2310620', 'Fe2(SO4)3': '4343674', 'ZnSO4': '1539120', 'MgSO4': '1000027', 'CaSO4': '1537315', 'Ag2SO4': '1509700', '(NH4)2SO4': '1528159', 'Na2SO3': '1010523', 'Ag2SO3': '1509693', 'Na2S2O3': '2310480', 'Na2CO3': '1527606', 'NaHCO3': '1011016', 'MgCO3': '9000096', 'ZnCO3': '9000099', 'FeCO3': '1548824', 'NH4HCO3': '9009605', 'NaNO3': '1011029', 'Cu(NO3)2': '1542184', 'Ca(NO3)2': '5910045', 'AgNO3': '1509468', 'NaNO2': '1010525', 'AgNO2': '1010262', 'NaClO4': '1010214', 'Mg(ClO4)2': '2018117', 'AgClO4': '1010574', 'CuSO4·5H2O': '1565849', 'NH4NO3': '9008080', 'NH4ClO4': '1533304', 'CaSO4·2H2O': '8103630', 'CaCl2·6H2O': '1001770', 'MgCl2·6H2O': '9011352', 'NaO2': '4124631', 'Na2O2': '4124685', 'CaO2': '1530292', 'AgO': '1509488'})
ENTRIES.update({'Fe': '5000217', 'CaMg(CO3)2': '1200014', 'NaClO3': '1010057'})
ENTRIES.update({'Mg2C3':'4350825','C3N4':'1534042'})
NOTES={'Mg2C3':'β-фаза · високий тиск', 'C3N4':'Метастабільна модель'}

root=Path(__file__).resolve().parents[1]/'app/src/main/resources/ua/naochno/app'
catalog={s['id']:s for s in json.loads((root/'naochno_chemistry.json').read_text())['substances']}
def read_cell(item):
 ident,cod=item
 try:
  url=f'https://www.crystallography.net/cod/{cod}.cif'; sleep(10); r=requests.get(f'https://cod.psdi.ac.uk/{cod}.cif',timeout=30);r.raise_for_status()
  s=gemmi.make_small_structure_from_block(gemmi.cif.read_string(r.text).sole_block()); sites=s.get_all_unit_cell_sites(); counts=Counter(a.element.name for a in sites)
  expected=catalog[ident]['atoms']; ratios=[counts[k]/v for k,v in expected.items()]
  if set(counts)!=set(expected) or not ratios or any(abs(a-ratios[0])>1e-5 for a in ratios) or any(abs(a.occ-1)>0.001 for a in sites): raise ValueError(f'composition/occupancy {counts}, {expected}')
  atoms=[]
  for a in sites:
   frac=gemmi.Fractional(a.fract.x%1,a.fract.y%1,a.fract.z%1);pos=s.cell.orthogonalize(frac);atoms.append({'element':a.element.name,'x':round(pos.x,5),'y':round(pos.y,5),'z':round(pos.z,5)})
  if len(atoms)>80: raise ValueError('cell too large')
  return ident,{'cod':cod,'url':url,'spacegroup':s.spacegroup_hm,'note':NOTES.get(ident,''),'atoms':atoms},None
 except Exception as e:return ident,None,str(e)

output=root/'crystal_structures.json'
existing=json.loads(output.read_text())['structures'] if output.exists() else {}
out={k:v for k,v in existing.items() if k in ENTRIES and v['cod']==ENTRIES[k]}
todo=[(k,v) for k,v in ENTRIES.items() if k not in out]
with ThreadPoolExecutor(max_workers=1) as pool:
 for ident,cell,error in pool.map(read_cell,todo):
  if error:print(ident,'SKIP',error,flush=True)
  else:
   out[ident]=cell
   print(ident,cell['cod'],len(cell['atoms']),flush=True)
if len(out)!=len(ENTRIES):
 raise SystemExit('Not all cells validated; original resource preserved')
(root/'crystal_structures.json').write_text(json.dumps({'structures':out},ensure_ascii=False,indent=2)+'\n')
