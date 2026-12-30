import skia
fx=skia.RuntimeEffect.MakeForShader(open('assets/lens.agsl').read())
def draw(x,action):
    b=skia.RuntimeShaderBuilder(fx)
    b.setChild('content',skia.GradientShader.MakeLinear([(0,0),(300,0)],[0xff101010,0xffa0a0a0]))
    for k,v in dict(size=[300.,80.],offset=[0.,0.],cornerRadii=[20.]*4,refractionHeight=16.,refractionAmount=-26.,depthEffect=.15,chromaticAberration=.36,finger=[float(x),40.],pressure=action,reach=92.).items():b.setUniform(k,v)
    surf=skia.Surface(300,80)
    surf.getCanvas().drawPaint(skia.Paint(Shader=b.makeShader()))
    return surf.makeImageSnapshot().toarray().astype(float)
base=draw(65,0.)
for x in [65,235]:
    diff=draw(x,1.)-base
    assert diff[40,x,0]>15 and diff[40,x,0]>2*diff[40,300-x,0]
print("Skia: dynamic highlight tracks finger, touch point brighter than background")
a=draw(145,1.)
fx=skia.RuntimeEffect.MakeForShader(open('assets/lens.agsl').read().replace('0.32 * pressure','0.0 * pressure'))
b=draw(145,1.)
assert (a[40,110,0]>b[40,110,0] and a[40,180,0]<b[40,180,0])
print("Touch lens bends samples toward contact")
fx=skia.RuntimeEffect.MakeForShader(open('assets/lens.agsl').read())
for w,h,r in [(362,67,32),(112,45,22.5),(48,100,24),(149,31,15),(362,138,30),(87,36,18),(336,43,21.5),(372,61,30)]:
    b=skia.RuntimeShaderBuilder(fx)
    b.setChild('content',skia.GradientShader.MakeLinear([(0,0),(w,0)],[0xff000000,0xffffffff]))
    for k,v in dict(size=[float(w),float(h)],offset=[0.,0.],cornerRadii=[float(r)]*4,refractionHeight=min(float(r),16.),refractionAmount=-min(26.,r*1.15),depthEffect=.18,chromaticAberration=.32,finger=[0.,0.],pressure=0.,reach=80.).items():b.setUniform(k,v)
    surf=skia.Surface(w,h)
    surf.getCanvas().drawPaint(skia.Paint(Shader=b.makeShader()))
    rgb=surf.makeImageSnapshot().toarray()
    assert rgb[h//2,2,0]>255*3/w and rgb[h//2,w-3,0]<255*(w-3)/w
    assert abs(int(rgb[h//2,w//2,0])-128)<5
print("Refract Map: all eight lens sizes refract both edges and preserve the center")
