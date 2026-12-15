package kr.sanseong.game;

/** One world-to-screen transform for terrain, touch picking and accessible map targets. */
final class FieldCamera {
    static final float MIN_ZOOM=1f, MAX_ZOOM=2.4f;
    static final float LEFT=-120, TOP=-40, RIGHT=1080, BOTTOM=520;
    private static final float HOME_X=480, HOME_Y=221;
    private float overviewY=HOME_Y;
    private float centerX=HOME_X, centerY=HOME_Y, zoom=MIN_ZOOM;
    private float fit=1;
    private int width,height;
    private Battle.Enemy followed;
    private Battle.Wagon cart;

    void resize(int w,int h,int commandMargin) {
        if(w<=0 || h<=0) return;
        width=w; height=h;
        float margin=Math.min(commandMargin,h*.14f);
        fit=Math.min(w/960f,(h-2*margin)/350f);
        constrain();
    }
    /** Fit the playable plots between the actual command rows, once per layout.
     * Keep the normal framing whenever possible. Panning and zooming remain free. */
    void layoutField(int w,int h,int unit,Battle.Stage stage,int leftWidth,int leftTop,
                     int rightWidth,int rightTop,int topLeftWidth) {
        boolean home=atHome();
        resize(w,h,unit*55/10);
        float base=fit,best=Float.MAX_VALUE;
        float nextHome=HOME_Y,chosen=base;
        for(int step=0;step<=23;step++) {
            float scale=base*(1-step*.02f);
            float gap=Math.max(unit*.65f,10*scale);
            // Keep the crown of the northern road on screen as the overview moves up.
            float low=Math.max(-h*.14f,unit*2.25f-h*.5f+(HOME_Y-92)*scale);
            float high=Math.min(h*.14f,h*.5f-(377-HOME_Y)*scale-gap);
            for(float[] p:stage.pads) {
                float x=w*.5f+(p[0]-HOME_X)*scale,y=h*.5f+(p[1]-HOME_Y)*scale;
                float top=x<topLeftWidth+gap?3.8f*unit:x>w-16*unit-gap?5.3f*unit:0;
                float bottom=x<leftWidth+gap?leftTop:x>w-rightWidth-gap?rightTop:h;
                low=Math.max(low,top+gap-y);
                high=Math.min(high,bottom-gap-y);
            }
            // Check the intersections with the four HUD edges as well as the road
            // vertices. A long diagonal can clip a corner with both ends in the clear.
            float inset=Math.max(unit*.28f,8*scale);
            for(Battle.Road road:stage.roads) {
                float x0=w*.5f+(road.path[0][0]-HOME_X)*scale;
                float y0=h*.5f+(road.path[0][1]-HOME_Y)*scale;
                for(float[] p:road.path) {
                    float x=w*.5f+(p[0]-HOME_X)*scale,y=h*.5f+(p[1]-HOME_Y)*scale;
                    float top=x<topLeftWidth+inset?3.8f*unit:x>w-16*unit-inset?5.3f*unit:0;
                    float bottom=x<leftWidth+inset?leftTop:x>w-rightWidth-inset?rightTop:h;
                    low=Math.max(low,top+inset-y);
                    high=Math.min(high,bottom-inset-y);
                    if(x!=x0) {
                        float min=Math.min(x0,x),max=Math.max(x0,x);
                        float dy=(y-y0)/(x-x0);
                        float edge=topLeftWidth+inset;
                        if(edge>=min && edge<=max)low=Math.max(low,3.8f*unit+inset-y0-dy*(edge-x0));
                        edge=w-16*unit-inset;
                        if(edge>=min && edge<=max)low=Math.max(low,5.3f*unit+inset-y0-dy*(edge-x0));
                        edge=leftWidth+inset;
                        if(edge>=min && edge<=max)high=Math.min(high,leftTop-inset-y0-dy*(edge-x0));
                        edge=w-rightWidth-inset;
                        if(edge>=min && edge<=max)high=Math.min(high,rightTop-inset-y0-dy*(edge-x0));
                    }
                    x0=x; y0=y;
                }
            }
            float offset=low>high?(low+high)*.5f:clamp(0,low,high);
            float score=Math.max(0,low-high)*6+Math.abs(offset)+step*unit*.7f;
            if(score<best) {
                best=score; chosen=scale; nextHome=HOME_Y-offset/scale;
            }
            if(low<=high)break;
        }
        fit=chosen; overviewY=nextHome;
        if(home)reset();
        else constrain();
    }
    float scale() { return fit*zoom; }
    float zoom() { return zoom; }
    float centerX() { return centerX; }
    float centerY() { return centerY; }
    float screenX(float x) { return width*.5f+(x-centerX)*scale(); }
    float screenY(float y) { return height*.5f+(y-centerY)*scale(); }
    float worldX(float x) { return centerX+(x-width*.5f)/scale(); }
    float worldY(float y) { return centerY+(y-height*.5f)/scale(); }

    /** Reuse the wave button to find the nearest off-screen group without changing zoom. */
    static final class Outside {
        private static final String[] LABELS={"왼쪽","오른쪽","위쪽","아래쪽"};
        private final int[] totals=new int[4];
        private int side=-1, count;
        Battle.Enemy lead;
        void clear() { lead=null; side=-1; count=0; }
        String direction() { return LABELS[side]; }
        int count() { return count; }

        // The lead can change without changing the text. Always keep its position current.
        boolean update(FieldCamera camera,Battle battle) {
            int oldSide=side,oldCount=count;
            clear();
            if(!camera.atHome() && camera.width>0 && camera.height>0 && battle.phase==Battle.Phase.WAVE) {
                java.util.Arrays.fill(totals,0);
                for(Battle.Enemy e:battle.enemies) {
                    if(e.hp<=0 || e.toGate()<=0)continue;
                    float x=camera.screenX(e.x),y=camera.screenY(e.y-(e.kind==3?25:16));
                    float dx=Math.abs(x-camera.width*.5f)-camera.width*.5f;
                    float dy=Math.abs(y-camera.height*.5f)-camera.height*.5f;
                    if(dx<=0 && dy<=0)continue;
                    int edge=dx>dy?(x<0?0:1):(y<0?2:3);
                    totals[edge]++;
                    if(lead==null || e.toGate()<lead.toGate()) { lead=e; side=edge; }
                }
                if(lead!=null) count=totals[side];
            }
            return side!=oldSide || count!=oldCount;
        }
    }

    boolean following() { return followed!=null; }
    boolean followsCart() { return cart!=null; }
    void release() { followed=null; cart=null; }
    boolean followCart(Battle.Wagon w) {
        if(zoom<=MIN_ZOOM || w==null || w.arrived || !w.following)return false;
        focus(w.x,w.y-22);
        cart=w;
        return true;
    }
    void showBoss(Battle.Enemy chief) {
        if(chief==null)return;
        if(followed==chief){release();return;}
        focus(chief.x,chief.y-26);
        if(zoom>MIN_ZOOM)followed=chief;
    }
    boolean track(Battle battle,float seconds) {
        float targetX,targetY;
        if(cart!=null) {
            if(battle.wagon!=cart || !cart.following || cart.arrived || zoom<=MIN_ZOOM) {
                release(); return false;
            }
            targetX=cart.x; targetY=cart.y-22;
        } else {
            if(followed==null)return false;
            if(followed!=battle.boss() || zoom<=MIN_ZOOM) { release(); return false; }
            targetX=followed.x; targetY=followed.y-26;
        }
        // An exponential ease smooths sudden corners. Camera time is real time even at 2×.
        float portion=1-(float)Math.exp(-14*Math.max(0,seconds));
        float x=centerX,y=centerY;
        centerX+=(targetX-x)*portion;
        centerY+=(targetY-y)*portion;
        constrain();
        return x!=centerX || y!=centerY;
    }

    void pan(float dx,float dy) {
        release();
        centerX-=dx/scale(); centerY-=dy/scale();
        constrain();
    }
    void focus(float worldX,float worldY) {
        release();
        centerX=worldX; centerY=worldY;
        constrain();
    }
    void pinch(float oldX,float oldY,float newX,float newY,float factor) {
        if(!(factor>0) || Float.isInfinite(factor)) return;
        release();
        float anchorX=worldX(oldX),anchorY=worldY(oldY);
        zoom=clamp(zoom*factor,MIN_ZOOM,MAX_ZOOM);
        centerX=anchorX-(newX-width*.5f)/scale();
        centerY=anchorY-(newY-height*.5f)/scale();
        constrain();
    }
    boolean atHome() {
        return zoom==MIN_ZOOM && Math.abs(centerX-HOME_X)<.1f && Math.abs(centerY-overviewY)<.1f;
    }
    void reset() { restore(HOME_X,overviewY,MIN_ZOOM); }
    void restore(float x,float y,float magnification) {
        if(!(x>=LEFT && x<=RIGHT && y>=TOP && y<=BOTTOM &&
                magnification>=MIN_ZOOM && magnification<=MAX_ZOOM)) return;
        release();
        centerX=x; centerY=y; zoom=magnification;
        if(width>0) constrain();
    }
    private void constrain() {
        float halfW=width*.5f/scale(),halfH=height*.5f/scale();
        // At full overview a compact display can already see the entire painting.
        // Let the user pan across the extended scenery to uncover a route or a command target.
        float minX=Math.min(HOME_X-68,LEFT+halfW),maxX=Math.max(HOME_X+68,RIGHT-halfW);
        float minY=Math.min(overviewY-41,TOP+halfH),maxY=Math.max(overviewY+41,BOTTOM-halfH);
        centerX=clamp(centerX,minX,maxX);
        centerY=clamp(centerY,minY,maxY);
    }
    private static float clamp(float value,float min,float max) {
        return Math.max(min,Math.min(max,value));
    }
}
