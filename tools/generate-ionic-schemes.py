#!/usr/bin/env python3
"""Build schematic, separate ions from PubChem; this is not a crystal structure."""
import json,re,collections,requests,math
from pathlib import Path
root=Path(__file__).resolve().parents[1]/'app/src/main/resources/ua/naochno/app'
catalog=json.loads((root/'naochno_chemistry.json').read_text())['substances']
# PubChem records for individual ions, with expected total charge.
T={'SO4':(1117,-2),'HSO4':(61778,-1),'CO3':(19660,-2),'HCO3':(769,-1),'NO3':(943,-1),'NO2':(946,-1),'SO3':(1099,-2),'HSO3':(104748,-1),'NH4':(223,1),'H2O':(962,0),'OH':(961,-1),'S2O3':(1084,-2),'S2O5':(159940,-2),'ClO':(61739,-1),'ClO2':(197148,-1),'ClO3':(104770,-1),'ClO4':(123351,-1),'CH3COO':(175,-1),'S':(29109,-2),'Cl':(312,-1),'O2_peroxide':(14774,-2),'O2_superoxide':(5359597,-1),'O':(190217,-2)}
Z={1:'H',6:'C',7:'N',8:'O',16:'S',17:'Cl'}
def get(key,cid,charge):
 url=f'https://pubchem.ncbi.nlm.nih.gov/rest/pug/compound/cid/{cid}/record/JSON?record_type=2d';r=requests.get(url,timeout=20);r.raise_for_status();c=r.json()['PC_Compounds'][0];assert c['charge']==charge

 if len(c['atoms']['aid'])==1:return {'atoms':[{'element':Z[c['atoms']['element'][0]],'x':0,'y':0}],'bonds':[],'charge':charge,'source':f'https://pubchem.ncbi.nlm.nih.gov/compound/{cid}'}
 co=next(x for x in c['coords'] if 1 in x['type']); conf=co['conformers'][0];pts=dict(zip(co['aid'],zip(conf['x'],conf['y'])));ids=c['atoms']['aid']; amap={v:i for i,v in enumerate(ids)}
 atoms=[{'element':Z[z],'x':pts[i][0],'y':pts[i][1]} for i,z in zip(ids,c['atoms']['element'])];b=c['bonds']; bonds=[{'a':amap[a],'b':amap[b],'order':o} for a,b,o in zip(b['aid1'],b['aid2'],b['order'])];return {'atoms':atoms,'bonds':bonds,'charge':charge,'source':f'https://pubchem.ncbi.nlm.nih.gov/compound/{cid}'}
# Reuse previously verified templates when rebuilding offline; each keeps its PubChem URL.
resource=root/'ionic_schemes.json'
previous=json.loads(resource.read_text())['structures'] if resource.exists() else {}
cached={c['source']:c for item in previous.values() for c in item['components'] if c.get('source')}
# The monatomic oxide ion (PubChem CID 190217) has no geometry or bonds to infer.
cached['https://pubchem.ncbi.nlm.nih.gov/compound/190217']={'atoms':[{'element':'O','x':0,'y':0}],'bonds':[],'charge':-2,'source':'https://pubchem.ncbi.nlm.nih.gov/compound/190217'}
templates={}
for key,(cid,charge) in T.items():
 source=f'https://pubchem.ncbi.nlm.nih.gov/compound/{cid}'
 template=cached.get(source)
 if template is None:template=get(key,cid,charge)
 if template['charge']!=charge:raise ValueError('Unexpected template charge '+key)
 templates[key]=template
out={};metals=['Na','Mg','Al','Fe','Cu','Ca','Zn','Ag']
for s in catalog:
 f=s['formula'];base,*hydrates=f.split('·'); water=0
 if base=='CH3COONa':base='NaCH3COO'
 if hydrates:
  m=re.fullmatch(r'(\d*)H2O',hydrates[0]);
  if not m:continue
  water=int(m.group(1) or 1)
 lead=re.match(r'^(\d+)(?=[A-Z(])',base);factor=int(lead.group(1)) if lead else 1
 if lead:base=base[lead.end():]
 components=[];remaining=base
 # Only uncomplicated ammonium/metal salts; reject mixed or basic salts.
 m=re.match(r'^\(NH4\)(\d*)|^NH4|^(Na|Mg|Al|Fe|Cu|Ca|Zn|Ag)(\d*)',remaining)
 if not m:continue
 cation=m.group(0); remaining=remaining[m.end():]
 if 'NH4' in cation: symbol='NH4';count=int(m.group(1) or 1) if m.group(1) is not None else 1
 else: symbol=m.group(2);count=int(m.group(3) or 1)
 m2=re.fullmatch(r'\((HSO4|HCO3|HSO3|S2O3|S2O5|ClO4|ClO3|ClO2|ClO|CH3COO|SO4|CO3|NO3|NO2|SO3|OH|Cl|S|O2|O)\)(\d+)|(HSO4|HCO3|HSO3|S2O3|S2O5|ClO4|ClO3|ClO2|ClO|CH3COO|SO4|CO3|NO3|NO2|SO3|OH|Cl|S|O2|O)(\d*)',remaining)
 if not m2:continue
 # Silver(I/III) oxide is a mixed-valence solid, not Ag(II) oxide.
 if s['id'] == 'AgO':continue
 anion=m2.group(1) or m2.group(3);ac=int(m2.group(2) or m2.group(4) or 1);anion=('O2_superoxide' if s['id']=='NaO2' else 'O2_peroxide') if anion=='O2' else anion;total=-templates[anion]['charge']*ac
 if total%count:continue
 q=total//count
 if q not in (1,2,3):continue
 if symbol=='NH4' and q!=1:continue
 for key,n in [(symbol,count*factor),(anion,ac*factor),('H2O',water)]:
  if key=='H2O' and n==0:continue
  if key in templates:t=templates[key]
  else:t={'atoms':[{'element':key,'x':0,'y':0}],'bonds':[],'charge':q,'source':None}
  for _ in range(n):components.append(t)
 actual=collections.Counter(a['element'] for c in components for a in c['atoms'])
 if actual!=s['atoms']:continue
 if sum(c['charge'] for c in components)!=0:continue
 out[s['id']]={'kind':'ionic_scheme','label':'Схема іонів','components':components}
(root/'ionic_schemes.json').write_text(json.dumps({'structures':out},ensure_ascii=False,indent=2)+'\n');print('Schemes:',len(out),', '.join(out))
