import struct,socket,sys,csv,zlib
pack=struct.pack
cities=bytearray(b'\0');ids={};blocks=[];data=bytearray();buf=bytearray();prev=b'';last=-1;size=0
def flush():
 if buf:data.extend(zlib.compress(buf,5));buf.clear()
for row in csv.reader(sys.stdin):
 a,b,_,cc,region,town,lat,lon=row
 ip=socket.inet_pton(socket.AF_INET6 if ':' in a else socket.AF_INET,a)
 key=(cc,town,lat,lon)
 if cc=='ZZ':num=0
 elif key in ids:num=ids[key]
 else:
  num=ids[key]=len(cities)
  text=(town or region).encode()[:255]
  cities.extend(pack('>ff2sB',float(lat),float(lon),cc.encode(),len(text))+text)
 if num==last and len(ip)==size:continue
 if len(buf)>=12288 or len(ip)!=size:
  flush();size=len(ip);blocks.append((ip,len(data)));prev=bytes(size)
 l=0
 while l<size and ip[l]==prev[l]:l+=1
 buf.append(l);buf.extend(ip[l:]);buf.extend(pack('>I',num)[1:])
 prev=ip;last=num
flush()
assert len(cities)<2**24
with open('assets/city.geo','wb') as f:
 f.write(pack('>III',len(blocks),len(cities),len(data)))
 for ip,pos in blocks:f.write(pack('>B16sI',len(ip),ip,pos))
 f.write(cities);f.write(data)
print(len(blocks),len(cities),len(data))
