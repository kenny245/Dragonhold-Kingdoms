"""Read shipped capital indexes directly. No world data, block queries or Forge."""
from pathlib import Path
import sys
from struct import unpack

root=Path(__file__).resolve().parents[2]/'src/resources/realm/kingdoms'
count=0
for h in range(1,8):
    files=list((root/'cities').glob(f'{h}-0-*.dki'))
    if not files:raise AssertionError(f'No city variants {h}')
    for path in sorted(files):
        with path.open('rb') as stream:
            def number():
                return unpack('>H',stream.read(2))[0]
            def word():
                return stream.read(number())
            assert stream.read(6)==b'DKC1'+bytes([h,0]),path
            stream.read(1)
            for _ in range(number()):word()
            courts=0
            for _ in range(number()):
                values=[word() for i in range(4)]
                if values[0]==b'court':courts+=1
                stream.read(13)
            for _ in range(stream.read(1)[0]):
                word()
                stream.read(14)
            n=stream.read(1)[0]
            print(path.name,'court',courts,'posts',n)
            assert 1<=n<=20 and courts>=1,path
            count+=1
    data=(root/'plans'/f'{h}_0.dk').read_bytes()
    assert data[:4]==b'DHK1' and 1<=data[5]<=20,h
    count+=1
print('Verified capital layouts',count)

sys.path.insert(0,str(root.parents[3]/'art'))
from streetmaps import crop_index
crop_index(True)
