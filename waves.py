from PIL import Image
import numpy as np
Y,X=np.mgrid[-.3:1.3:2304j,-.4:1.4:1458j].astype('f')
for n,colors in enumerate([
 [[24,93,207],[50,179,201],[53,79,216],[18,137,168]],
 [[106,47,215],[162,108,253],[76,78,220],[213,86,184]],
 [[0,127,133],[22,213,167],[31,105,173],[68,207,206]],
 [[179,51,43],[251,129,54],[174,49,82],[241,95,36]]]):
 rgb=np.zeros(X.shape+(3,),dtype='f')+[[4,10,22],[12,5,26],[2,15,20],[23,7,13]][n]
 for i,(v,col) in enumerate(zip([.33,.48,.63,.89],colors)):
  d=Y-v+[.22,.19,.16,.24][n]*np.sin([3,-4,5,2.7][n]*X+[-1.6,1.3,-1,1][n]+i*[.55,.65,.46,.61][n])+[.13,-.08,.04,.12][n]*X
  rgb*=np.where(d[:,:,None]>0,.16,1)
  l=np.exp(-abs(d)*11)*(.53+.45*np.cos(5*X+i))+.32*np.exp(-abs(d)*63)
  rgb+=l[:,:,None]*col+np.exp(-abs(d[:,:,None])*550)*[96,120,143]
 Image.fromarray(np.uint8(np.clip(rgb,0,255))).save('assets/wave%d.png'%n,compress_level=3)
