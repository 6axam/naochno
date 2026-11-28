#!/usr/bin/env python3
"""Formal ionic compositions. Charges and spatial separation are schematic."""
import collections,json
from pathlib import Path
p=Path(__file__).resolve().parents[1]/'app/src/main/resources/ua/naochno/app'
schemes=json.loads((p/'ionic_schemes.json').read_text())['structures']
catalog={x['id']:x for x in json.loads((p/'naochno_chemistry.json').read_text())['substances']}
def component(element,charge,source):
 return {'atoms':[{'element':element,'x':0,'y':0}],'bonds':[],'charge':charge,'source':source}
RSC='https://edu.rsc.org/download?ac=541082'
HYDRIDE='https://pubchem.ncbi.nlm.nih.gov/compound/166653'
CARBON='https://wrap.warwick.ac.uk/id/eprint/18384/'
components={'Cu':component('Cu',2,None),'Na':component('Na',1,None),'Zn':component('Zn',2,None),'Mg':component('Mg',2,None),'Ca':component('Ca',2,None),'Al':component('Al',3,None),'H-':component('H',-1,HYDRIDE),'N3-':component('N',-3,RSC),'C4-':component('C',-4,CARBON)}
for k in ['NaOH','Na2CO3']:
 for c in schemes[k]['components']:
  a=collections.Counter(x['element'] for x in c['atoms'])
  if a=={'O':1,'H':1}: components['OH']=c
  if a=={'C':1,'O':3}: components['CO3']=c
components['C3-4']={'atoms':[{'element':'C','x':-1,'y':0},{'element':'C','x':0,'y':0},{'element':'C','x':1,'y':0}],'bonds':[{'a':0,'b':1,'order':2},{'a':1,'b':2,'order':2}],'charge':-4,'source':'https://pubs.acs.org/doi/10.1021/ic00041a018'}
assert 'OH' in components and 'CO3' in components
FORMULAS={'Cu2(OH)2CO3':{'Cu':2,'OH':2,'CO3':1},'Cu3(OH)2(CO3)2':{'Cu':3,'OH':2,'CO3':2},'NaH':{'Na':1,'H-':1},'ZnH2':{'Zn':1,'H-':2},'Mg3N2':{'Mg':3,'N3-':2},'Ca3N2':{'Ca':3,'N3-':2},'Zn3N2':{'Zn':3,'N3-':2},'Al4C3':{'Al':4,'C4-':3},'Mg2C3':{'Mg':2,'C3-4':1}}
out={}
for ident,parts in FORMULAS.items():
 cs=[components[k] for k,count in parts.items() for _ in range(count)]
 counts=collections.Counter(a['element'] for c in cs for a in c['atoms'])
 assert counts==catalog[ident]['atoms'],(ident,counts,catalog[ident]['atoms'])
 assert sum(c['charge'] for c in cs)==0,ident
 out[ident]={'kind':'ionic_scheme','label':'Формальний склад · не будова' if ident=='ZnH2' else 'Умовна схема іонів · не кристал','components':cs}
schemes.update(out)
(p/'ionic_schemes.json').write_text(json.dumps({'structures':schemes},ensure_ascii=False,indent=2)+'\n')
print('validated',len(out),'formal compositions')
