# Source: Natural Earth 1:50m Admin 0, public domain.
# python atlas_pack.py ../mapdata/countries.json
import sys,json,math,struct
features=json.load(open(sys.argv[1]))['features']
def project(x,y):
 return x/360,math.asinh(math.tan(math.radians(max(-85,min(85,y)))))/(2*math.pi)
with open('assets/political.bin','wb') as file:
 def put(fmt,*p):file.write(struct.pack('>'+fmt,*p))
 def text(s):
  b=s.encode('utf8');put('H',len(b));file.write(b)
 put('i',len(features))
 for f in sorted(features,key=lambda f:f['properties']['LABELRANK']):
  p=f['properties'];g=f['geometry']
  text(p['ISO_A2_EH']);text(p['NAME_RU'] or p['NAME']);text(p['NAME'])
  put('ffBB',*project(p['LABEL_X'],p['LABEL_Y']),int(p['MAPCOLOR7'])%7,int(p['LABELRANK']))
  pp=g['coordinates'] if g['type']=='MultiPolygon' else [g['coordinates']]
  put('i',len(pp))
  for poly in pp:
   put('i',len(poly))
   for ring in poly:
    pts=[project(*z[:2]) for z in ring]
    put('i',len(pts))
    for x,y in pts:put('ff',x,y)
