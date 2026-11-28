#!/usr/bin/env python3
"""Regenerate the bundled 2D molecular drawings from the PubChem PUG REST API.

The reviewed map pins PubChem identities by CID and InChIKey. Formula-only
matches cannot distinguish isomers. The map covers discrete molecular entries.
It omits solids represented by formula units. Ambiguous names such as butene
and xylene are represented by one explicitly labelled example isomer. N2O5 and
Cl2O6 can have ionic solids.

https://pubchem.ncbi.nlm.nih.gov/docs/pug-rest
https://pubchem.ncbi.nlm.nih.gov/docs/data-specification
"""

from collections import Counter, defaultdict, deque
import json
from math import cos, isfinite, radians, sin
from pathlib import Path
import re
from time import sleep
from urllib.error import HTTPError, URLError
from urllib.request import urlopen


RESOURCE_DIR = (
    Path(__file__).resolve().parents[1] / 'app/src/main/resources/ua/naochno/app'
)
PUBCHEM = 'https://pubchem.ncbi.nlm.nih.gov'
NIST_WATER_ANGLE = 'https://cccbdb.nist.gov/listangleexp3x.asp?bi=32&descript=aHOH&mi=3'
ELEMENTS = {1: 'H', 6: 'C', 7: 'N', 8: 'O', 16: 'S', 17: 'Cl'}
STEREO_ANNOTATIONS = {1: 'crossed', 3: 'wavy', 5: 'wedge-up', 6: 'wedge-down'}
FORMULA_TOKEN = re.compile(r'([A-Z][a-z]?)([1-9][0-9]*)?')

# Catalog ID, PubChem CID, InChIKey, identity name, and optional form note.
IDENTITIES = [
    ('C4H8', 7844, 'VXNZUUAINFGPBY-UHFFFAOYSA-N', '1-butene', 'One possible isomer'),
    ('C5H10', 8004, 'YWAKXRMUMFPDSH-UHFFFAOYSA-N', '1-pentene', 'One possible isomer'),
    ('C6H12', 11597, 'LIKMAJRDDDTEIG-UHFFFAOYSA-N', '1-hexene', 'One possible isomer'),
    ('C4H6', 7846, 'KDKYADYSIPSCCQ-UHFFFAOYSA-N', '1-butyne', 'One possible isomer'),
    ('C5H8', 12309, 'IBXNCJKFFQIKKY-UHFFFAOYSA-N', '1-pentyne', 'One possible isomer'),
    ('C8H10', 7237, 'CTQNGGLPUBDAKN-UHFFFAOYSA-N', 'o-xylene', 'One possible isomer'),
    ('C3H7OH', 1031, 'BDERNNFJNOPAEC-UHFFFAOYSA-N', '1-propanol', 'One possible isomer'),
    ('C4H9OH', 263, 'LRHPLDYGYMQRHN-UHFFFAOYSA-N', '1-butanol', 'One possible isomer'),
    ('N2O5', 66242, 'ZWWCURLKEXEFQT-UHFFFAOYSA-N', 'dinitrogen pentoxide', 'Molecular gas phase'),
    ('Cl2O6', 101946322, 'BMVIIZAOKBSWDS-UHFFFAOYSA-N', 'chloryl perchlorate', 'Molecular gas phase'),
    ('H2', 783, 'UFHFLCQGNIYNRP-UHFFFAOYSA-N', 'molecular hydrogen'),
    ('O2', 977, 'MYMOFIZGZYHOMD-UHFFFAOYSA-N', 'molecular oxygen'),
    ('O3', 24823, 'CBENFWSGALASAD-UHFFFAOYSA-N', 'ozone'),
    ('N2', 947, 'IJGRMHOSHXDMSA-UHFFFAOYSA-N', 'dinitrogen'),
    ('Cl2', 24526, 'KZBUYRJDOAKODT-UHFFFAOYSA-N', 'molecular chlorine'),
    ('S8', 66348, 'JLQNHALFVCURHW-UHFFFAOYSA-N', 'cyclooctasulfur'),
    ('H2O', 962, 'XLYOFNOQVPJJNP-UHFFFAOYSA-N', 'water'),
    ('H2O2', 784, 'MHAJPDPJQMAIIY-UHFFFAOYSA-N', 'hydrogen peroxide'),
    ('CO', 281, 'UGFAIRIUMAVXCW-UHFFFAOYSA-N', 'carbon monoxide'),
    ('CO2', 280, 'CURLTUGMZLYLDI-UHFFFAOYSA-N', 'carbon dioxide'),
    ('N2O', 948, 'GQPLMRYTRLFLPF-UHFFFAOYSA-N', 'nitrous oxide'),
    ('NO', 145068, 'MWUXSHHQAYIFBG-UHFFFAOYSA-N', 'nitric oxide'),
    ('N2O3', 61526, 'LZDSILRDTDCIQT-UHFFFAOYSA-N', 'dinitrogen trioxide'),
    ('NO2', 3032552, 'JCXJVPUVTGWSNB-UHFFFAOYSA-N', 'nitrogen dioxide'),
    ('N2O4', 25352, 'WFPZPJSADLPSON-UHFFFAOYSA-N', 'dinitrogen tetroxide'),
    ('SO2', 1119, 'RAHZWNYVWXNFOC-UHFFFAOYSA-N', 'sulfur dioxide'),
    ('SO3', 24682, 'AKEJUJNQAAGONA-UHFFFAOYSA-N', 'sulfur trioxide', 'Monomeric sulfur trioxide'),
    ('Cl2O', 24646, 'RCJVRSBWZCNNQT-UHFFFAOYSA-N', 'dichlorine monoxide'),
    ('ClO2', 24870, 'OSVXSBDYLRYLIG-UHFFFAOYSA-N', 'chlorine dioxide'),
    ('Cl2O7', 123272, 'SCDFUIZLRPEIIH-UHFFFAOYSA-N', 'dichlorine heptoxide'),
    ('HCl', 313, 'VEXZGXHMUGYJMC-UHFFFAOYSA-N', 'hydrogen chloride'),
    ('H2S', 402, 'RWSOTUBLDIXVET-UHFFFAOYSA-N', 'hydrogen sulfide'),
    ('H2SO3', 1100, 'LSNNMFCWUKXFEE-UHFFFAOYSA-N', 'sulfurous acid', 'Gas-phase molecular sulfurous acid'),
    ('H2SO4', 1118, 'QAOWNCQODCNURD-UHFFFAOYSA-N', 'sulfuric acid'),
    ('H2CO3', 767, 'BVKZGUZCCUSVTD-UHFFFAOYSA-N', 'carbonic acid'),
    ('HNO2', 24529, 'IOVCWXUNBOPUCH-UHFFFAOYSA-N', 'nitrous acid'),
    ('HNO3', 944, 'GRYLNZFGIOXLOG-UHFFFAOYSA-N', 'nitric acid'),
    ('HClO', 24341, 'QWPPOHNGKGFGJK-UHFFFAOYSA-N', 'hypochlorous acid'),
    ('HClO2', 24453, 'QBWCMBCROVPCKQ-UHFFFAOYSA-N', 'chlorous acid'),
    ('HClO3', 19654, 'XTEGARKTQYYJKE-UHFFFAOYSA-N', 'chloric acid'),
    ('HClO4', 24247, 'VLTRZXGMWDSKGL-UHFFFAOYSA-N', 'perchloric acid'),
    ('HCN', 768, 'LELOWRISYMNNSU-UHFFFAOYSA-N', 'hydrogen cyanide'),
    ('HSCN', 781, 'ZMZDMBWJUHKJPS-UHFFFAOYSA-N', 'thiocyanic acid'),
    ('HN3', 24530, 'JUINSXZKUKVTMD-UHFFFAOYSA-N', 'hydrazoic acid'),
    ('H2S2O7', 62682, 'VFNGKCDDZUSWLR-UHFFFAOYSA-N', 'disulfuric acid'),
    ('H2S2O8', 24413, 'JRKICGRDRMAZLK-UHFFFAOYSA-N', 'peroxydisulfuric acid'),
    ('SCl2', 25353, 'FWMUJAIKEJWSSY-UHFFFAOYSA-N', 'sulfur dichloride'),
    ('S2Cl2', 24807, 'PXJJSXABGXMUSU-UHFFFAOYSA-N', 'disulfur dichloride'),
    ('CCl4', 5943, 'VZGDMQKNWNREIO-UHFFFAOYSA-N', 'carbon tetrachloride'),
    ('NCl3', 61437, 'QEHKBHWEUPXBCW-UHFFFAOYSA-N', 'nitrogen trichloride'),
    ('CS2', 6348, 'QGJOPFRUJISHPQ-UHFFFAOYSA-N', 'carbon disulfide'),
    ('NH3', 222, 'QGZKDVFQNNGYKY-UHFFFAOYSA-N', 'ammonia'),
    ('N2H4', 9321, 'OAKJQQAXSVQMHS-UHFFFAOYSA-N', 'hydrazine'),
    ('CH4', 297, 'VNWKTOKETHGBQD-UHFFFAOYSA-N', 'methane'),
    ('C2H6', 6324, 'OTMSDBZUPAUEDD-UHFFFAOYSA-N', 'ethane'),
    ('C3H8', 6334, 'ATUOYWHBWRKTHZ-UHFFFAOYSA-N', 'propane'),
    ('C4H10', 7843, 'IJDNQMDRQITEOD-UHFFFAOYSA-N', 'butane'),
    ('C5H12', 8003, 'OFBQJSOFQDEBGM-UHFFFAOYSA-N', 'pentane'),
    ('C6H14', 8058, 'VLKZOEOYAKHREP-UHFFFAOYSA-N', 'hexane'),
    ('C7H16', 8900, 'IMNFDUFMRHMDMM-UHFFFAOYSA-N', 'heptane'),
    ('C8H18', 356, 'TVMXDCGIABBOFY-UHFFFAOYSA-N', 'octane'),
    ('C9H20', 8141, 'BKIMMITUMNQMOS-UHFFFAOYSA-N', 'nonane'),
    ('C10H22', 15600, 'DIOQZVSQGTUSAI-UHFFFAOYSA-N', 'decane'),
    ('C2H4', 6325, 'VGGSQFUCUMXWEO-UHFFFAOYSA-N', 'ethene'),
    ('C3H6', 8252, 'QQONPFPTGQHPMA-UHFFFAOYSA-N', 'propene'),
    ('C2H2', 6326, 'HSFWRNGVRCDJHI-UHFFFAOYSA-N', 'ethyne'),
    ('C3H4', 6335, 'MWWATHDPGQKSAR-UHFFFAOYSA-N', 'propyne'),
    ('C6H6', 241, 'UHOVQNZJYSORNB-UHFFFAOYSA-N', 'benzene'),
    ('C7H8', 1140, 'YXFVVABEGXRONW-UHFFFAOYSA-N', 'toluene'),
    ('C10H8', 931, 'UFWIBTONFRDIAS-UHFFFAOYSA-N', 'naphthalene'),
    ('C14H10', 8418, 'MWPLVEDNUUSJAV-UHFFFAOYSA-N', 'anthracene'),
    ('CH3OH', 887, 'OKKJLVBELUTLKV-UHFFFAOYSA-N', 'methanol'),
    ('C2H5OH', 702, 'LFQSCWFLJHTTHZ-UHFFFAOYSA-N', 'ethanol'),
    ('C2H6O2', 174, 'LYCAIKOWRPUZTN-UHFFFAOYSA-N', 'ethylene glycol'),
    ('C3H8O3', 753, 'PEDCQBHIVMGVHV-UHFFFAOYSA-N', 'glycerol'),
    ('CH2O', 712, 'WSFSSNUMVMOOMR-UHFFFAOYSA-N', 'formaldehyde'),
    ('CH3CHO', 177, 'IKHGUXGNUITLKF-UHFFFAOYSA-N', 'acetaldehyde'),
    ('C3H6O', 180, 'CSCPPACGZOOCGX-UHFFFAOYSA-N', 'acetone'),
    ('C6H5OH', 996, 'ISWSIDIOOBJBQZ-UHFFFAOYSA-N', 'phenol'),
    ('HCOOH', 284, 'BDAGIHXWWSANSR-UHFFFAOYSA-N', 'formic acid'),
    ('CH3COOH', 176, 'QTBSBXVTEAMEQO-UHFFFAOYSA-N', 'acetic acid'),
    ('C3H6O2', 1032, 'XBDQKXXYIPTUBI-UHFFFAOYSA-N', 'propionic acid'),
    ('C4H8O2', 264, 'FERIUCNNQQJTOY-UHFFFAOYSA-N', 'butyric acid'),
    ('C2H2O4', 971, 'MUBZPKHOEPUJKR-UHFFFAOYSA-N', 'oxalic acid'),
    ('C3H6O3', 612, 'JVTAAEKCZFNVCJ-UHFFFAOYSA-N', 'lactic acid', 'Stereochemistry unspecified'),
    ('C6H8O7', 311, 'KRKNYBCHXYNGOX-UHFFFAOYSA-N', 'citric acid'),
    ('C4H6O6', 875, 'FEWJPZIEWOKRBE-UHFFFAOYSA-N', '2,3-dihydroxybutanedioic acid', 'Stereochemistry unspecified'),
    ('C7H6O2', 243, 'WPYMKLBDIGXBTP-UHFFFAOYSA-N', 'benzoic acid'),
    ('C6H12O6', 5793, 'WQZGKKKJIJFFOK-GASJEMHNSA-N', 'glucose', 'D-glucopyranose with unspecified anomer'),
    ('C12H22O11', 5988, 'CZMRCDWAGMRECN-UGDNZRGBSA-N', 'sucrose'),
    ('C6H8O6', 54670067, 'CIWBSHSKHKDKBQ-JLAZNSOCSA-N', 'ascorbic acid', 'L-ascorbic acid (vitamin C)'),
    ('CH4N2O', 1176, 'XSQUKJJJFZCRTK-UHFFFAOYSA-N', 'urea'),
    ('C2H5NO2', 750, 'DHMQDGOQFOQNFH-UHFFFAOYSA-N', 'glycine'),
    ('C3H7NO2', 602, 'QNAYBMKLOCPYGJ-UHFFFAOYSA-N', 'alanine', 'Stereochemistry unspecified'),
    ('C3H7NO2S', 594, 'XUJNEKJLAYXESH-UHFFFAOYSA-N', 'cysteine', 'Stereochemistry unspecified'),
    ('C5H11NO2S', 876, 'FFEARJCKVFRZRR-UHFFFAOYSA-N', 'methionine', 'Stereochemistry unspecified'),
    ('C8H10N4O2', 2519, 'RYYVLZVUVIJVGH-UHFFFAOYSA-N', 'caffeine'),
    ('C9H8O4', 2244, 'BSYNRYMUTXBXSQ-UHFFFAOYSA-N', 'aspirin'),
    ('C9H13NO3', 838, 'UCTWMZQNUQWSLP-UHFFFAOYSA-N', 'adrenaline', 'Stereochemistry unspecified'),
    ('C8H11NO2', 681, 'VYFYYTLLBUKUHU-UHFFFAOYSA-N', 'dopamine'),
    ('C10H12N2O', 5202, 'QZAYGJVTTNCVMB-UHFFFAOYSA-N', 'serotonin'),
    ('CH3OCH3', 8254, 'LCGLNKUTAGEVQW-UHFFFAOYSA-N', 'dimethyl ether'),
    ('C6H12O6_239', 2723872, 'LKDRXBCSQODPBY-VRPWFDPXSA-N', 'fructose', 'D-fructopyranose with unspecified anomer'),
    ('CH3Cl', 6327, 'NEHMKBQYUWJMIP-UHFFFAOYSA-N', 'chloromethane'),
    ('CH2Cl2', 6344, 'YMWUJEATGCHHMB-UHFFFAOYSA-N', 'dichloromethane'),
    ('CHCl3', 6212, 'HEDRZPFGACZZDS-UHFFFAOYSA-N', 'chloroform'),
    ('C2H5Cl', 6337, 'HRYZWHHZPQKTII-UHFFFAOYSA-N', 'chloroethane'),
    ('C2H3Cl', 6338, 'BZHJMEDXRYGGRV-UHFFFAOYSA-N', 'vinyl chloride'),
    ('C6H5Cl', 7964, 'MVPPADPHJFYWMZ-UHFFFAOYSA-N', 'chlorobenzene'),
    ('C2Cl4', 31373, 'CYTYCFOTNPOANT-UHFFFAOYSA-N', 'tetrachloroethene'),
    ('C2HCl3', 6575, 'XSTXAVWGXDQKEL-UHFFFAOYSA-N', 'trichloroethene'),
]


def fetch_records(cids):
    """Fetch 2D records in small batches using PubChem's numeric identifiers."""
    records = {}
    for start in range(0, len(cids), 20):
        batch = ','.join(str(cid) for cid in cids[start:start + 20])
        url = f'{PUBCHEM}/rest/pug/compound/cid/{batch}/record/JSON?record_type=2d'
        for attempt in range(3):
            try:
                with urlopen(url, timeout=30) as response:
                    compounds = json.load(response)['PC_Compounds']
                break
            except URLError as error:
                if attempt == 2 or isinstance(error, HTTPError) and error.code < 429:
                    raise
                sleep(2 ** attempt)
        for compound in compounds:
            records[compound['id']['id']['cid']] = compound
    if records.keys() != set(cids):
        raise ValueError(f'PubChem returned different CIDs: {set(cids) ^ records.keys()}')
    return records


def expand_formula(formula):
    tokens = FORMULA_TOKEN.findall(formula)
    if ''.join(symbol + count for symbol, count in tokens) != formula or not tokens:
        raise ValueError(f'Expected a simple molecular formula: {formula}')
    return [symbol for symbol, count in tokens for _ in range(int(count or '1'))]


def build_structure(substance, compound, cid, expected_key, name, form=''):
    properties = {prop['urn']['label']: prop['value'] for prop in compound['props']}
    inchi_key = properties['InChIKey']['sval']
    molecular_formula = properties['Molecular Formula']['sval']
    formula_order = expand_formula(substance['formula'])
    composition = Counter(formula_order)
    if inchi_key != expected_key:
        raise ValueError(f'PubChem InChIKey changed for CID {cid}: {inchi_key}')
    if composition != substance['atoms'] or composition != Counter(expand_formula(molecular_formula)):
        raise ValueError(f'Formula mismatch: {substance["formula"]} and {molecular_formula}')
    if compound['charge'] != 0 or compound['count']['covalent_unit'] != 1:
        raise ValueError('Expected one neutral covalently bonded unit')
    if compound['count']['isotope_atom'] != 0:
        raise ValueError('Unexpected isotope label')

    coordinates, = [entry for entry in compound['coords'] if 1 in entry['type']]
    conformer, = coordinates['conformers']
    points = dict(zip(coordinates['aid'], zip(conformer['x'], conformer['y'], strict=True), strict=True))
    source_atoms = compound['atoms']
    ids_by_element = defaultdict(deque)
    for atom_id, element in zip(source_atoms['aid'], source_atoms['element'], strict=True):
        ids_by_element[ELEMENTS[element]].append(atom_id)
    if Counter({element: len(ids) for element, ids in ids_by_element.items()}) != composition:
        raise ValueError('PubChem explicit atom counts do not match the catalog')
    if points.keys() != set(source_atoms['aid']):
        raise ValueError('PubChem 2D coordinates do not cover every atom')

    charges = {entry['aid']: entry['value'] for entry in source_atoms.get('charge', [])}
    atoms = []
    index_by_id = {}
    for symbol in formula_order:
        atom_id = ids_by_element[symbol].popleft()
        x, y = points[atom_id]
        if not isfinite(x) or not isfinite(y):
            raise ValueError(f'Nonfinite coordinates for atom {atom_id}')
        index_by_id[atom_id] = len(atoms)
        atom = {'element': symbol, 'x': x, 'y': y}
        if charges.get(atom_id):
            atom['charge'] = charges[atom_id]
        atoms.append(atom)

    bonds = build_bonds(compound['bonds'], conformer.get('style'), index_by_id, points)
    validate_connected(bonds, len(atoms))
    source = {
        'database': 'PubChem',
        'cid': cid,
        'url': f'{PUBCHEM}/compound/{cid}',
        'name': name,
        'inchi_key': inchi_key,
        'molecular_formula': molecular_formula,
    }
    if form:
        source['form'] = form
    if cid == 962:
        angle = 104.5
        half_angle = radians(angle / 2)
        half_width, height = round(sin(half_angle), 8), round(cos(half_angle), 8)
        hydrogen_positions = iter((-half_width, half_width))
        for atom in atoms:
            if atom['element'] == 'O':
                atom.update(x=0, y=height)
            else:
                atom.update(x=next(hydrogen_positions), y=0)
        source['coordinates'] = {
            'database': 'NIST CCCBDB',
            'url': NIST_WATER_ANGLE,
            'bond_angle_degrees': angle,
            'note': 'Replaces the PubChem depiction coordinates with an oxygen-up, unit-bond-length drawing based on the experimental H–O–H angle.',
        }
    return {'source': source, 'atoms': atoms, 'bonds': bonds}


def build_bonds(record, style, index_by_id, points):
    by_pair = {}
    for from_id, to_id, order in zip(record['aid1'], record['aid2'], record['order'], strict=True):
        pair = frozenset((from_id, to_id))
        if pair in by_pair or points[from_id] == points[to_id] or order not in (1, 2, 3, 4):
            raise ValueError(f'Invalid bond: {from_id}, {to_id}, {order}')
        by_pair[pair] = {'a': index_by_id[from_id], 'b': index_by_id[to_id], 'order': order}

    if style:
        annotations = zip(style['aid1'], style['aid2'], style['annotation'], strict=True)
        for from_id, to_id, annotation in annotations:
            bond = by_pair.get(frozenset((from_id, to_id)))
            if bond is None:
                raise ValueError(f'Annotation refers to unknown bond {from_id}, {to_id}')
            if annotation == 8:
                bond['aromatic'] = True
            elif annotation in STEREO_ANNOTATIONS:
                bond['a'] = index_by_id[from_id]
                bond['b'] = index_by_id[to_id]
                bond['stereo'] = STEREO_ANNOTATIONS[annotation]
    return list(by_pair.values())


def validate_connected(bonds, atom_count):
    neighbours = [[] for _ in range(atom_count)]
    for bond in bonds:
        a, b = bond['a'], bond['b']
        neighbours[a].append(b)
        neighbours[b].append(a)
    seen = {0}
    pending = [0]
    while pending:
        for neighbour in neighbours[pending.pop()]:
            if neighbour not in seen:
                seen.add(neighbour)
                pending.append(neighbour)
    if len(seen) != atom_count:
        raise ValueError('Molecular graph has disconnected atoms')


def main():
    source = json.loads((RESOURCE_DIR / 'naochno_chemistry.json').read_text(encoding='utf-8'))
    substances = {row['id']: row for row in source['substances']}
    records = fetch_records([cid for _, cid, *_ in IDENTITIES])
    structures = {}
    for substance_id, cid, *identity in IDENTITIES:
        try:
            structures[substance_id] = build_structure(substances[substance_id], records[cid], cid, *identity)
        except (KeyError, ValueError) as error:
            raise ValueError(f'{substance_id} (PubChem CID {cid}): {error}') from error
    result = {'schema_version': 1, 'structures': structures}
    destination = RESOURCE_DIR / 'molecular_structures.json'
    destination.write_text(json.dumps(result, indent=2, allow_nan=False) + '\n', encoding='utf-8')
    print(f'Wrote {len(structures)} verified molecular structures to {destination}')


if __name__ == '__main__':
    main()
