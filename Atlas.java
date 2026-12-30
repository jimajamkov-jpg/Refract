package app.refract.vpn;
import android.graphics.*;
import java.util.*;
import java.io.*;
final class Atlas {
 static final int[] COLOR={0xff33586a,0xff565475,0xff36655f,0xff495f79,0xff5b5869,0xff495f59,0xff3f6378};
 static final class Shape {
  final Path path=new Path(),small=new Path();
  final RectF box=new RectF();
  Shape(DataInputStream in)throws IOException{
   path.setFillType(Path.FillType.EVEN_ODD);small.setFillType(Path.FillType.EVEN_ODD);
   for(int r=in.readInt();r>0;r--){
    int size=in.readInt();float u=0,v=0;
    for(int i=0;i<size;i++){
     float x=in.readFloat()*4096,y=-in.readFloat()*4096;
     if(i==0){path.moveTo(x,y);small.moveTo(x,y);u=x;v=y;}
     else {path.lineTo(x,y);if(Math.abs(u-x)+Math.abs(v-y)>2.6){small.lineTo(x,y);u=x;v=y;}}
    }
    path.close();small.close();
   }
   path.computeBounds(box,true);
  }
 }
 static final class Country {
  String code,ru,en;float x,y;int color,rank;
  Shape[] shapes;
  Country(DataInputStream in)throws IOException{
   code=in.readUTF();ru=in.readUTF();en=in.readUTF();x=in.readFloat();y=in.readFloat();
   color=COLOR[in.readUnsignedByte()];rank=in.readUnsignedByte();
   shapes=new Shape[in.readInt()];for(int k=0;k<shapes.length;k++)shapes[k]=new Shape(in);
  }
 }
 final Country[] countries;
 final Paint fill=new Paint(1),line=new Paint(1),text=new Paint(1);
 final RectF clip=new RectF();
 final ArrayList<RectF> labels=new ArrayList<>();
 Atlas(InputStream stream)throws IOException{
  try(DataInputStream in=new DataInputStream(new BufferedInputStream(stream))){
   countries=new Country[in.readInt()];for(int i=0;i<countries.length;i++)countries[i]=new Country(in);
  }
  line.setStyle(Paint.Style.STROKE);line.setColor(0xff142b39);line.setStrokeJoin(Paint.Join.ROUND);
  text.setTextAlign(Paint.Align.CENTER);text.setShadowLayer(2,0,1,0xcc081420);
 }
 static double lat(double latitude){
  double y=Math.min(1.484,Math.max(-1.484,latitude));return Math.log(Math.tan(Math.PI/4+y/2))/(2*Math.PI);
 }
 static double wrap(double x){return x-Math.floor(x+.5);}
 void draw(Canvas c,float w,float h,float cx,float cy,double lon,double lat,float size,String active,Typeface face,boolean en,ArrayList<RectF> avoid){
  float scale=size/4096,dy=cy+(float)lat*size;
  line.setStrokeWidth(.85f/scale);
  for(int k=-1;k<=1;k++){
   float dx=cx+((float)-lon+k)*size;
   clip.set(-dx/scale,-dy/scale,(w-dx)/scale,(h-dy)/scale);
   if(clip.left>2048||clip.right< -2048)continue;
   c.save();c.translate(dx,dy);c.scale(scale,scale);
   for(Country country:countries){
    fill.setColor(country.code.equals(active)?0xff287969:country.color);
    for(Shape s:country.shapes){
     if(!RectF.intersects(clip,s.box)||Math.max(s.box.width(),s.box.height())*scale<.68f)continue;
     Path p=size>1600?s.path:s.small;c.drawPath(p,fill);c.drawPath(p,line);
    }
   }
   c.restore();
  }
  text.setTypeface(face);labels.clear();labels.addAll(avoid);
  for(int pass=0;pass<2;pass++)for(Country a:countries){
   boolean main=a.code.equals(active);
   if(main!=(pass==0)||(!main&&a.rank>size/550f+1))continue;
   float x=cx+(float)wrap(a.x-lon)*size,y=dy-a.y*size;
   if(x<0||x>w||y<104||y>h-242)continue;
   String name=en?a.en:a.ru;
   text.setTextSize(main?14:size<1300?10:12);text.setColor(main?0xffc2ffef:0xffe0e8ef);
   float half=text.measureText(name)/2+5;
   if(x-half<2||x+half>w-2)continue;
   for(int j=0;j<(main?3:1);j++){
    float b=y+(j==1?-24:j==2?24:0);
    RectF rect=new RectF(x-half,b-10,x+half,b+9);
    boolean clear=true;for(RectF r:labels)if(RectF.intersects(r,rect)){clear=false;break;}
    if(clear){c.drawText(name,x,b+4,text);labels.add(rect);break;}
   }
  }
 }
}
