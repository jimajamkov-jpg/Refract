package app.refract.vpn;

/** Touch tracking adapted from Backdrop's InteractiveHighlight and LiquidButton.
 * Input coordinates in layout units. Motion is integrated independently of frame rate. */
final class GlassMotion {
    float x0,y0,x,y,dx,dy,vx,vy,amount,rate;
    long downAt;
    int owner=-1,screen=-1;
    boolean held,traveled;
    void begin(float px,float py,int id,int section,long t){
        owner=id;screen=section;downAt=t;
        x=x0=px;y=y0=py;dx=dy=vx=vy=rate=amount=0;
        held=true;traveled=false;
    }
    void track(float px,float py){
        if(!held)return;
        x=px;y=py;
        float a=x-x0,b=y-y0;
        if(a*a+b*b>121)traveled=true;
    }
    boolean pull(long t){return traveled&&screen==0&&(owner==0||owner>0&&owner!=15&&t-downAt>=185);}
    void release(){held=false;}
    boolean tick(long now,float frame,boolean enabled){
        if(!enabled||screen<0){amount=dx=dy=rate=vx=vy=0;return false;}
        boolean down=held||now-downAt<82;
        float dt=Math.min(40,frame)/8000f;
        float tx=held?12f*(float)Math.tanh((x-x0)/68f):0;
        float ty=held?12f*(float)Math.tanh((y-y0)/68f):0;
        for(int i=0;i<8;i++){
            // Backdrop's damping ratio 0.5 and stiffness 300 on release.
            rate+=((down?1-amount:-amount)*300f-17.32f*rate)*dt;
            amount+=rate*dt;
            float spring=held?1500f:300f,drag=held?57f:17.32f;
            vx+=((tx-dx)*spring-drag*vx)*dt;
            vy+=((ty-dy)*spring-drag*vy)*dt;
            dx+=vx*dt;dy+=vy*dt;
        }
        if(!down&&Math.abs(amount)+Math.abs(rate)+Math.abs(dx)+Math.abs(dy)+Math.abs(vx)+Math.abs(vy)<.036f){
            screen=-1;amount=dx=dy=0;return false;
        }
        return !held||Math.abs(1-amount)+Math.abs(tx-dx)+Math.abs(ty-dy)+Math.abs(rate)+Math.abs(vx)+Math.abs(vy)>.006f;
    }
    boolean touches(int section,float left,float top,float right,float bottom){
        return section==screen&&x0>=left&&x0<=right&&y0>=top&&y0<=bottom;
    }
}
