package app.refract.vpn;
class GlassCheck{
 public static void main(String[] args){
  for(int step:new int[]{7,8,11,16,24,33,40}){
   GlassMotion g=new GlassMotion();
   g.begin(50,280,0,0,0);g.track(51,284);
   if(g.pull(200))throw new AssertionError();
   g.track(75,420);
   if(!g.pull(30)||!g.touches(0,20,20,80,500))throw new AssertionError();
   for(int t=0;t<400;t+=step)g.tick(t,step,true);
   if(g.dy<9||g.amount<.9f||g.dx<1)throw new AssertionError();
   g.release();
   for(int t=400;t<2400;t+=step)g.tick(t,step,true);
   if(g.amount!=0||g.dx!=0||g.dy!=0)throw new AssertionError();
   g.begin(70,50,2,0,0);g.track(120,50);
   if(g.pull(100)||!g.pull(230))throw new AssertionError();
   if(g.tick(300,step,false))throw new AssertionError();
  }
  System.out.println("Glass drag, release, tap, motion off and swipe routing OK");
 }
}
