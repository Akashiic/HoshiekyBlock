# Lê blocos e tile entities de um .mca (Anvil, 1.7.10) sem dependências.
import sys, zlib, struct, io
def nbt(f):
    def rd(t):
        if t==1: return struct.unpack('>b',f.read(1))[0]
        if t==2: return struct.unpack('>h',f.read(2))[0]
        if t==3: return struct.unpack('>i',f.read(4))[0]
        if t==4: return struct.unpack('>q',f.read(8))[0]
        if t==5: return struct.unpack('>f',f.read(4))[0]
        if t==6: return struct.unpack('>d',f.read(8))[0]
        if t==7: n=struct.unpack('>i',f.read(4))[0]; return f.read(n)
        if t==8: n=struct.unpack('>H',f.read(2))[0]; return f.read(n).decode('utf8','replace')
        if t==9:
            et=f.read(1)[0]; n=struct.unpack('>i',f.read(4))[0]; return [rd(et) for _ in range(n)]
        if t==10:
            d={}
            while True:
                tt=f.read(1)[0]
                if tt==0: return d
                k=f.read(struct.unpack('>H',f.read(2))[0]).decode(); d[k]=rd(tt)
        if t==11: n=struct.unpack('>i',f.read(4))[0]; return list(struct.unpack('>%di'%n,f.read(4*n)))
        raise Exception('tag %d'%t)
    t=f.read(1)[0]; f.read(struct.unpack('>H',f.read(2))[0]); return rd(t)
def chunk(path, cx, cz):
    with open(path,'rb') as fh: data=fh.read()
    i=4*((cx&31)+(cz&31)*32); off=(int.from_bytes(data[i:i+3],'big'))*4096
    if off==0: return None
    ln=struct.unpack('>i',data[off:off+4])[0]; comp=data[off+4]
    raw=zlib.decompress(data[off+5:off+4+ln])
    return nbt(io.BytesIO(raw))['Level']
class World:
    def __init__(s, path): s.dir=path; s.cache={}
    def lvl(s,cx,cz):
        import os
        if (cx,cz) not in s.cache:
            f=os.path.join(s.dir,'r.%d.%d.mca'%(cx>>5,cz>>5))
            s.cache[(cx,cz)]=chunk(f,cx,cz) if os.path.exists(f) else None
        return s.cache[(cx,cz)]
    def block(s,x,y,z):
        L=s.lvl(x>>4,z>>4)
        if L is None: return None
        for sec in L['Sections']:
            if sec['Y']==y>>4:
                i=(y&15)*256+(z&15)*16+(x&15)
                bid=sec['Blocks'][i]
                if 'Add' in sec: bid += ((sec['Add'][i>>1]>>((i&1)*4))&15)<<8
                meta=(sec['Data'][i>>1]>>((i&1)*4))&15
                return (bid,meta)
        return (0,0)
    def tiles(s,cx,cz):
        L=s.lvl(cx,cz); return [] if L is None else L.get('TileEntities',[])
