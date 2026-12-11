#!/usr/bin/env python3
"""Fallback for the original translators' 2018.2.0 Textus Receptus OSIS release."""
import sys, pathlib, io, zipfile, re, urllib.request, xml.etree.ElementTree as ET
root=pathlib.Path(sys.argv[1]).resolve()
sys.path.insert(0,str(root/'tools'))
from prepare_bible import verify, DEST, MAX, CODES
URL='https://github.com/blivre/BibliaLivre/releases/download/2018.2.0/bliv-tr_osis.zip'
OSIS='Gen Exod Lev Num Deut Josh Judg Ruth 1Sam 2Sam 1Kgs 2Kgs 1Chr 2Chr Ezra Neh Esth Job Ps Prov Eccl Song Isa Jer Lam Ezek Dan Hos Joel Amos Obad Jonah Mic Nah Hab Zeph Hag Zech Mal Matt Mark Luke John Acts Rom 1Cor 2Cor Gal Eph Phil Col 1Thess 2Thess 1Tim 2Tim Titus Phlm Heb Jas 1Pet 2Pet 1John 2John 3John Jude Rev'.split()
assert len(OSIS)==len(CODES)==66
mapping=dict(zip(OSIS,CODES))
def convert(raw):
    if re.search(rb'<!\s*(?:DOCTYPE|ENTITY)',raw,re.I): raise ValueError('DTD proibido')
    src=ET.fromstring(raw)
    verses={}
    ref=None
    chunks=[]
    def flush():
        nonlocal ref,chunks
        if ref is not None:
            value=' '.join(''.join(chunks).split())
            if not value or ref in verses: raise ValueError('Versículo vazio ou duplicado: '+str(ref))
            verses[ref]=value
        ref=None; chunks=[]
    def walk(node):
        nonlocal ref,chunks
        tag=node.tag.split('}')[-1]
        if tag in {'note','title','reference','header','figure','caption','milestone','index','rdg'}: return
        if tag=='verse':
            if node.get('eID'):
                flush();return
            flush()
            rawid=node.get('osisID') or node.get('sID') or ''
            match=re.fullmatch(r'([A-Za-z0-9]+)\.([1-9][0-9]*)\.([1-9][0-9]{0,2}[a-zA-Z]?)',rawid)
            if not match or match[1] not in mapping: raise ValueError('Referência OSIS não suportada: '+rawid)
            ref=(mapping[match[1]],int(match[2]),match[3])
        if ref is not None and node.text: chunks.append(node.text)
        for child in node:
            walk(child)
            if ref is not None and child.tail: chunks.append(child.tail)
        if tag=='verse' and not node.get('sID'): flush()
        if tag in {'chapter','div'} and ref is not None and (tag=='chapter' and node.get('eID') or tag=='div' and node.get('type')=='book'): flush()
    walk(src);flush()
    out=ET.Element('usfx')
    for code in CODES:
        b=ET.SubElement(out,'book',id=code); chapter=None
        for (bc,ch,v),value in verses.items():
            if bc!=code: continue
            if ch!=chapter: ET.SubElement(b,'c',id=str(ch));chapter=ch
            ET.SubElement(b,'v',id=v).tail=value
            ET.SubElement(b,'ve')
    mem=io.BytesIO()
    with zipfile.ZipFile(mem,'w',zipfile.ZIP_DEFLATED) as z:z.writestr('bible.xml',ET.tostring(out,encoding='utf-8',xml_declaration=True))
    data=mem.getvalue(); counts=verify(data);return data,counts
req=urllib.request.Request(URL,headers={'User-Agent':'CadernoBiblicoPro/18.2'})
with urllib.request.urlopen(req,timeout=45) as f: data=f.read(MAX+1)
if len(data)>MAX:raise ValueError('Pacote grande demais')
with zipfile.ZipFile(io.BytesIO(data)) as z:
    files=z.infolist()
    if len(files)>256 or sum(x.file_size for x in files)>80*1024*1024:raise ValueError('Pacote acima do limite')
    xmls=[x for x in files if not x.is_dir() and x.filename.lower().endswith('.xml')]
    if len(xmls)!=1: raise ValueError('Esperado um único XML OSIS')
    raw=z.read(xmls[0])
data,counts=convert(raw)
DEST.parent.mkdir(parents=True,exist_ok=True)
tmp=DEST.with_suffix('.tmp');tmp.write_bytes(data);tmp.replace(DEST)
print('Bíblia Livre 2018.2.0 TR convertida do OSIS e validada:',counts)
print('Autores: Diego Santos, Mario Sérgio e Marco Teles. CC BY 3.0 Brasil. Fonte: '+URL)
