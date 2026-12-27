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
