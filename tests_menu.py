s=open("Main.java").read()
with open('../MenuTests.java','w') as f:
 f.write('''import java.util.*;
 class MenuTests {
 static class Paint {static class Style{static int STROKE;}void setStyle(int a){}void setStrokeWidth(float a){}void setTextSize(float a){}void setTypeface(int a){}float measureText(String x){return 9*x.length();}}
 static class Color {static int argb(int a,int b,int c,int d){return 0;}}
 static class SystemClock{static long uptimeMillis(){return 0;}}
 static class Canvas {void drawLine(float a,float b,float c,float d,Paint p){}void drawRoundRect(float a,float b,float c,float d,float e,float f,Paint p){}void drawCircle(float a,float b,float c,Paint p){}}
 static class RectF{float a,b,c,d;RectF(float l,float y,float r,float e){a=l;b=y;c=r;d=e;}}
 RectF[] targets=new RectF[40];float[] grow=new float[40];Canvas canvas=new Canvas();Paint p=new Paint();
 float h,w=386;int white,mint,soft,face,base,lastToggle,profile,speed,edge,tint,shade,timeout,mtu,resolver;
 boolean material;int colorIndex;int[] selectedColors=new int[4];boolean en,busy,buzz,motion,hide,extended,meta,share,remember,follow,disp,strong,lastShare,lastMeta;
 long switched; String[] clients={"Refract","Happ","INCY"},dns={"a","b","c"}; String result="",lastAgent="",lastHost="";
 Object pending,photo;int theme,rate;String[] waveNames(){return new String[]{"Ocean","Sunset","Refract","Iris","Jade","Ember"};}static class Book {List entries=new ArrayList();} Book book=new Book();List<String> imported=new ArrayList<>();String t(String a,String b){return a;}String host(){return "example.org";}String ua(){return "agent";}String state(boolean f){return "off";}
 void ink(int a){}void label(String x,float a,float b,float c,int i,float e){if(e<=0||b>h)throw new AssertionError(x+" "+b);}void glass(float a,float b,float c,float d,float e,int t){if(d>h)throw new AssertionError();}void postInvalidateOnAnimation(){}
 ''')
 f.write("int opacity,bend;boolean opt(String k){return false;}Set<String> set(String k){return new HashSet<>();}Map<String,String> prefs=new HashMap<>();")
 f.write(s[s.index("        void toolsPage"):s.index("        Set<String> set(")].replace("prefs.contains(","prefs.containsKey("))
 f.write(s[s.index("        boolean recording;"):s.index("        void options(")])
 f.write('''public static void main(String[]args){new MenuTests().run();}
 void run(){recording=true;
 for(int style=0;style<2;style++)for(int page:new int[]{1,2,3,4,5,6,7,8,11,12,13,14,15})for(h=578;h<950;h+=4){
 material=style==1;Arrays.fill(targets,null);layout(page,0);
 for(int i=0;i<40;i++){RectF r=targets[i];if(r==null)continue;if(r.d>h||r.a<0||r.c>w)throw new AssertionError();
 for(int j=0;j<i;j++){RectF q=targets[j];if(q!=null&&Math.min(q.c,r.c)-Math.max(q.a,r.a)>.1&&Math.min(q.d,r.d)-Math.max(q.b,r.b)>.1)throw new AssertionError("page "+page+" targets "+i+" "+j);}}}
 System.out.println("13 grouped screens, 93 heights: targets OK");}}
 ''')
