package app.refract.vpn;

final class ServerPager {
    float position,velocity,anchor;
    int target;
    boolean held;
    static int stop(int first,int size){return Math.min(size,first+3);}
    static float pingTop(int size){return size>3?315:Math.min(size,3)*88+12;}
    static boolean pingHit(float y,int size){
        float top=pingTop(size);
        return size>0&&y>=top&&y<=top+48;
    }
    static boolean needsProbe(boolean running,boolean manual,long elapsed){
        return !running&&(manual||elapsed>=60000);
    }
    static int pages(int size){return (size+2)/3;}
    static int bound(int n,int size){return Math.max(0,Math.min(pages(size)-1,n));}
    static boolean horizontal(float x,float y){return Math.abs(x)>9&&Math.abs(x)>Math.abs(y)*1.12f;}
    void reset(int cursor){held=false;position=target=cursor/3;velocity=0;}
    void begin(){held=true;anchor=position;velocity=0;}
    void move(float distance,int size){
        float next=anchor+Math.max(-1,Math.min(1,distance));
        float last=Math.max(0,pages(size)-1);
        position=next<0?next*.16f:next>last?last+(next-last)*.16f:next;
    }
    void release(float speed,int size,boolean cancel){
        held=false;
        if(cancel){velocity=0;return;}
        float travel=position-anchor;
        int direction=Math.abs(speed)>1.45f&&Math.abs(travel)>.044f?(speed>0?1:-1):0;
        int dest=direction!=0?Math.round(anchor)+direction:
            Math.abs(travel)>.23f?Math.round(anchor)+(travel>0?1:-1):Math.round(position);
        target=bound(dest,size);
        velocity=Math.max(-4,Math.min(4,speed));
    }
    boolean tick(float ms,int duration,boolean animate){
        if(held)return false;
        if(!animate){reset(target*3);return false;}
        if(position==target&&velocity==0)return false;
        float omega=24*290f/duration;
        float step=Math.min(ms,40)*.000125f;
        for(int i=0;i<8;i++){
            velocity+=((target-position)*omega*omega-1.68f*omega*velocity)*step;
            position+=velocity*step;
        }
        if(Math.abs(position-target)<.0006f&&Math.abs(velocity)<.02f){reset(target*3);return false;}
        return true;
    }
}
