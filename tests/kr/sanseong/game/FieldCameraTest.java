package kr.sanseong.game;

/** Regression checks for camera math independent of Android gesture delivery. */
public final class FieldCameraTest {
    private static void near(float actual,float expected) {
        if(Math.abs(actual-expected)>.002f) throw new AssertionError(actual+" != "+expected);
    }
    private static void check(boolean result,String description) {
        if(!result) throw new AssertionError(description);
    }
    private static void exercise(int width,int height) {
        FieldCamera c=new FieldCamera();
        c.resize(width,height,89);
        check(c.atHome(),"home after layout");
        near(c.screenX(480),width*.5f); near(c.screenY(221),height*.5f);
        for(int map=0;map<Battle.MAP_COUNT;map++) {
            Battle.Stage stage=Battle.map(map);
            for(int part=-1;part<stage.roads.length;part++) for(float[] plot:part<0?stage.pads:stage.roads[part].path) {
                near(c.worldX(c.screenX(plot[0])),plot[0]); near(c.worldY(c.screenY(plot[1])),plot[1]);
                check(c.screenX(plot[0])>=0 && c.screenX(plot[0])<=width && c.screenY(plot[1])>=0 &&
                        c.screenY(plot[1])<=height,"overview must contain route and plots on map "+map);
            }
        }
        float startX=c.screenX(480), startY=c.screenY(221);
        c.pan(40,40);
        check((c.screenX(480)>startX || c.screenY(221)>startY) && !c.atHome(),
                "the overview can pan toward remaining painted map area");
        c.reset();
        float focusX=width*.6f,focusY=height*.44f;
        float x=c.worldX(focusX),y=c.worldY(focusY);
        c.pinch(focusX,focusY,focusX-13,focusY+19,1.85f);
        near(c.worldX(focusX-13),x); near(c.worldY(focusY+19),y);
        near(c.zoom(),1.85f);
        float px=c.screenX(380),py=c.screenY(287);
        c.pan(-50,18);
        near(c.screenX(380),px-50); near(c.screenY(287),py+18);
        c.focus(580,249);
        near(c.screenX(580),width*.5f); near(c.screenY(249),height*.5f);
        c.focus(934,205);
        check(c.screenX(934)>=0 && c.screenX(934)<width,"focus keeps the gate-side threat visible");
        near(c.zoom(),1.85f);
        c.pinch(width*.5f,height*.5f,width*.5f,height*.5f,12);
        near(c.zoom(),FieldCamera.MAX_ZOOM);
        c.pan(-50000,-50000);
        near(c.worldX(width),FieldCamera.RIGHT); near(c.worldY(height),FieldCamera.BOTTOM);
        c.pan(50000,50000);
        near(c.worldX(0),FieldCamera.LEFT); near(c.worldY(0),FieldCamera.TOP);
        c.pinch(focusX,focusY,focusX,focusY,.00001f);
        near(c.zoom(),1);
        c.restore(Float.NaN,220,1.7f); near(c.zoom(),1);
        c.reset();
        c.pinch(width/2f,height/2f,width/2f,height/2f,1.9f);
        c.pan(19,-13);
        float cx=c.centerX(),cy=c.centerY(),z=c.zoom();
        c.resize(width-15,height,89);
        near(c.centerX(),cx); near(c.centerY(),cy); near(c.zoom(),z);
        FieldCamera resumed=new FieldCamera();
        resumed.restore(cx,cy,z); resumed.resize(width-15,height,89);
        near(resumed.screenX(300),c.screenX(300)); near(resumed.screenY(340),c.screenY(340));
    }
    private static void framed(int w,int h,float d,float font) {
        FieldCamera c=new FieldCamera();
        int widthDp=Math.round(w/d);
        boolean compact=h/d<345 || widthDp<640;
        int button=Math.round((widthDp<490?48:compact?52:64)+(font-1)*16);
        int right=Math.round((7+(compact?92:104)+(widthDp<490?56:65))*d);
        int bottom=h-Math.round((compact?63:70)*d);
        int height=Math.round((Math.round((compact?52:67)+(font-1)*10)+(compact?15:33))*d);
        int topWidth=Math.round((widthDp>760?255:198)*d);
        for(int map=0;map<Battle.MAP_COUNT;map++) {
            Battle.Stage stage=Battle.map(map);
            int n=stage.roads.length+2;
            int left=n*(Math.round(Math.min(button,Math.max(48,(widthDp-182)/n))*d)+Math.round(2*d))+Math.round(7*d);
            c.reset();
            c.layoutField(w,h,Math.round(d*10),stage,left,h-height,right,bottom,topWidth);
            check(c.atHome(),"overview after front change");
            for(int i=0;i<stage.pads.length;i++) {
                float x=c.screenX(stage.pads[i][0]),y=c.screenY(stage.pads[i][1]);
                String id="map "+map+" plot "+i+" on "+w+"x"+h+": "+x+","+y;
                check(x>left || y<h-height,"under left commands "+id);
                check(x<w-right || y<bottom,"under wave controls "+id);
                check(x>topWidth || y>37*d,"under stats "+id);
                check(x<w-160*d || y>53*d,"under zoom "+id);
            }
            for(Battle.Road lane:stage.roads)for(int j=1;j<lane.path.length;j++) {
                float[] p=lane.path[j-1],q=lane.path[j];
                int nSamples=(int)Math.ceil(lane.ends[j]-lane.ends[j-1]);
                for(int i=0;i<=nSamples;i++) {
                    float t=i/(float)nSamples;
                    float x=c.screenX(p[0]+(q[0]-p[0])*t),y=c.screenY(p[1]+(q[1]-p[1])*t);
                    if(x<0 || x>=w || y<0 || y>=h || x<=left && y>=h-height ||
                            x>=w-right && y>=bottom || x<=topWidth && y<=37*d || x>=w-160*d && y<=53*d)
                        throw new AssertionError("covered road on map "+map+" on "+w+"x"+h+": "+x+","+y);
                }
            }
            c.pan(17,-8);
            check(!c.atHome(),"the full overview still pans");
            c.reset();
            c.pinch(w*.5f,h*.5f,w*.5f,h*.5f,1.75f);
            c.pan(24,36);
            float x=c.centerX(), y=c.centerY();
            c.layoutField(w,h,Math.round(d*10),stage,left,h-height,right,bottom,topWidth);
            near(c.centerX(),x); near(c.centerY(),y);
            c.reset();
            check(c.atHome(),"reset after gestures");
        }
    }
    private static void followBoss() {
        FieldCamera c=new FieldCamera();
        c.resize(1600,720,89);
        Battle b=new Battle(1,1,Battle.Mode.SIEGE);
        b.wave=b.totalWaves-1;
        b.startWave();
        Battle.Enemy boss=new Battle.Enemy(3,8,500,41,b.stage.roads[1]);
        boss.x=420; boss.y=300; b.enemies.add(boss);
        c.showBoss(boss);
        check(!c.following(),"overview remains manually controlled");
        c.restore(480,221,1.6f);
        c.showBoss(boss);
        check(c.following(),"zoomed banner follows the commander");
        near(c.screenX(boss.x),800); near(c.screenY(boss.y-26),360);
        boss.x=563; boss.y=160;
        c.track(b,1f/60f);
        check(c.centerX()>420 && c.centerX()<563,"ease at direction change");
        for(int i=0;i<60;i++)c.track(b,1f/60f);
        near(c.screenX(boss.x),800);near(c.screenY(boss.y-26),360);
        c.showBoss(boss); check(!c.following(),"second tap unlocks the view");
        c.showBoss(boss);
        c.pan(30,0);
        check(!c.following() && !c.track(b,.05f),"drag takes priority");
        c.showBoss(boss); c.pinch(800,360,800,360,1.1f);
        check(!c.following(),"pinch takes priority");
        c.showBoss(boss); c.focus(440,200);
        check(!c.following(),"gate and flank focus take priority");
        c.showBoss(boss); boss.hp=0; c.track(b,.03f);
        check(!c.following(),"defeated boss is released");
        near(c.zoom(),1.76f);
        c.reset();
        check(c.atHome(),"return from tracking to overview");
    }
    private static void escortCamera() {
        Battle b=new Battle(3,1,Battle.Mode.CONVOY);
        FieldCamera c=new FieldCamera(); c.resize(1600,720,89);
        check(!c.followCart(null) && !c.followCart(b.wagon),"no implicit view changes");
        b.toggleEscort(); check(!c.followCart(b.wagon),"unzoomed escort keeps overview");
        c.restore(480,221,1.6f);
        check(c.followCart(b.wagon) && !c.following(),"cart and leader tracking are separate");
        near(c.screenX(b.wagon.x),800);
        // A high switchback can be nearer the painted top edge than half a view.
        check(Math.abs(c.screenY(b.wagon.y-22)-360)<110,"cart in safe center band");
        b.startWave(); b.update(.25f);
        check(c.track(b,.04f),"escort camera moves");
        c.pan(103,12);
        check(!c.followsCart() && !c.track(b,.04f) && b.wagon.following,"manual pan keeps escort");
        c.followCart(b.wagon); c.pinch(800,360,800,360,1.1f);
        check(!c.followsCart() && b.wagon.following,"pinch overrides camera only");
        c.followCart(b.wagon); c.focus(420,180);
        check(!c.followsCart(),"gate takes priority");
        c.followCart(b.wagon); b.orderHero(360,256);
        check(!c.track(b,.03f) && !c.followsCart(),"new hero order cancels follow");
        b.toggleEscort(); c.followCart(b.wagon); b.wagon.arrive(b);
        check(!c.track(b,.03f) && !c.followsCart(),"arrived");
        c.reset(); check(c.atHome(),"return to overview");
    }
    private static void flanks() {
        Battle b=new Battle(3,0,Battle.Mode.SIEGE);
        FieldCamera c=new FieldCamera();
        FieldCamera.Outside edge=new FieldCamera.Outside();
        c.resize(1600,720,89);
        Battle.Enemy west=new Battle.Enemy(0,1,100,5,b.stage.roads[0]);
        Battle.Enemy east=new Battle.Enemy(3,2,100,5,b.stage.roads[1]);
        Battle.Enemy rear=new Battle.Enemy(1,3,100,5,b.stage.roads[1]);
        west.x=60; east.x=900; rear.x=880;
        west.y=east.y=rear.y=220;
        east.progress=east.road.pathLength-300;
        b.enemies.add(west); b.enemies.add(east); b.enemies.add(rear);
        c.pinch(800,360,800,360,2);
        check(!edge.update(c,b) && edge.lead==null,"no orders in preparation");
        b.startWave();
        check(edge.update(c,b) && edge.lead==east && edge.count()==2 && edge.direction().equals("오른쪽"),"nearest group");
        check(!edge.update(c,b),"stable arrows");
        c.focus(east.x,east.y-20);
        near(c.zoom(),2);
        check(edge.update(c,b) && edge.lead==west && edge.count()==1 && edge.direction().equals("왼쪽"),"focus right");
        west.hp=0;
        check(edge.update(c,b) && edge.lead==null,"fallen attackers hidden");
        c.reset();
        check(!edge.update(c,b) && edge.lead==null,"overview");
        c.pinch(800,360,800,360,2.4f);
        east.x=480; east.y=102; rear.progress=rear.road.pathLength;
        check(edge.update(c,b) && edge.lead==east && edge.direction().equals("위쪽"),"top, ignoring breached enemies");
        east.y=360;
        check(edge.update(c,b) && edge.direction().equals("아래쪽"),"bottom");
        c.reset();
        check(edge.update(c,b) && edge.lead==null,"overview clears off-screen orders");
    }
    public static void main(String[] args) {
        followBoss();
        escortCamera();
        flanks();
        framed(960,420,1.625f,1.3f); framed(1280,600,2.5f,1.3f);
        framed(2340,954,2.625f,1); framed(1600,720,1.625f,1);
        framed(960,540,2,1); framed(2160,1080,3,1); framed(1520,720,2.5f,1);
        framed(1280,800,2,1); framed(1920,1080,3,1); framed(1080,480,2,1.3f);
        exercise(1100,480); exercise(1600,720); exercise(1280,800); exercise(2400,900);
        framed(1600,1200,1.5f,1); framed(1600,1200,1.5f,1.3f);
        framed(1440,1440,2,1.3f); framed(1280,960,1.5f,1);
        exercise(960,420); exercise(2340,954); exercise(1600,1200); exercise(1440,1440);
        System.out.println("FieldCameraTest passed for 8 gesture and 14 HUD layouts on "+Battle.MAP_COUNT+" maps");
    }
}
