package kr.sanseong.game;

import android.graphics.*;
import android.graphics.drawable.Drawable;

/** Painted command portrait with a persistent, high-contrast caption behind the native button text. */
final class OrderMedallion extends Drawable {
    static final int ESCORT=14, GUARDIAN=16;
    private final Bitmap sheet;
    private final Rect frame;
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final RectF dst=new RectF();
    private final float dp,caption;
    private final int accent;
    private boolean enabled,pressed,selected,choose;
    private float progress=-1;
    private int hits=-1;

    OrderMedallion(CommandScreen screen,int index,float labelHeight,boolean ally) {
        boolean escort=index==ESCORT;
        sheet=escort?screen.art.cartMark():index>=GUARDIAN?screen.art.guardians:
                index>=12?screen.art.festivalOrders:index>=8?screen.art.veteranOrders:
                index>=4?screen.art.extraOrders:screen.art.orders;
        index%=4;
        int tile=sheet.getWidth()/2, x=index%2*tile, y=index/2*tile;
        frame=escort?new Rect(0,0,sheet.getWidth(),sheet.getHeight()):new Rect(x,y,x+tile,y+tile);
        dp=screen.getResources().getDisplayMetrics().density;
        caption=labelHeight;
        accent=ally?0xffffcb66:index==2?0xffffca57:index==3?0xff8ddaef:0xff8cf2bd;
    }
    void progress(float ratio) {
        if(progress==ratio)return;
        progress=ratio; invalidateSelf();
    }
    boolean charge(int count) {
        if(hits==count)return false;
        hits=count; invalidateSelf(); return true;
    }
    void chooser(boolean open) {
        if(choose==open)return;
        choose=open; invalidateSelf();
    }
    @Override public boolean isStateful() {return true;}
    @Override public int getIntrinsicWidth() {return frame.width();}
    @Override public int getIntrinsicHeight() {return frame.height();}
    @Override protected boolean onStateChange(int[] states) {
        boolean down=false,active=false,chosen=false;
        for(int state:states) {
            if(state==android.R.attr.state_pressed || state==android.R.attr.state_focused)down=true;
            if(state==android.R.attr.state_enabled)active=true;
            if(state==android.R.attr.state_selected)chosen=true;
        }
        if(pressed==down && enabled==active && selected==chosen)return false;
        pressed=down; enabled=active; selected=chosen; invalidateSelf(); return true;
    }
    @Override public void draw(Canvas c) {
        Rect bounds=getBounds();
        if(caption==0) {
            c.drawBitmap(sheet,frame,bounds,p);
            return;
        }
        float cx=bounds.exactCenterX(),bt=bounds.bottom;
        float diameter=Math.min(bounds.width()-3*dp,bounds.height()-caption+5*dp);
        float r=diameter*.5f,cy=bt-caption+6*dp-r+(pressed?dp:0);
        p.setStyle(Paint.Style.FILL);p.setColor(0xd4161617);
        c.drawCircle(cx,cy+dp,r+dp,p);
        dst.set(cx-r,cy-r,cx+r,cy+r);
        p.setColor(0xffffffff);
        c.drawBitmap(sheet,frame,dst,p);
        if(!enabled) {
            p.setColor(0x620a1928); c.drawCircle(cx,cy,r*.94f,p);
        }
        if(progress>=0) {
            dst.inset(2.9f*dp,2.9f*dp);
            p.setColor(0x8a16232f);c.drawArc(dst,-90+360*progress,360*(1-progress),true,p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp*2.2f);
            p.setColor(accent); c.drawArc(dst,-90,progress*360,false,p);
        }
        if(selected || pressed) {
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.2f*dp);
            p.setColor(0xfff9efad);c.drawCircle(cx,cy,r,p);
        }
        if(choose) {
            float x=cx+r*.74f, y=cy-r*.63f;
            p.setStyle(Paint.Style.FILL); p.setColor(0xff241c17);
            c.drawCircle(x,y,7.8f*dp,p);
            p.setColor(0xffffdb7b); c.drawCircle(x,y,6.7f*dp,p);
            p.setColor(0xff382615); p.setStrokeWidth(dp*1.8f);
            c.drawLine(x-3.6f*dp,y-1.3f*dp,x,y+2*dp,p);
            c.drawLine(x+3.6f*dp,y-1.3f*dp,x,y+2*dp,p);
        }
        if(hits>=0) {
            // Four small separated segments stay on the rim, leaving the face unobstructed.
            dst.set(cx-r,cy-r,cx+r,cy+r);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(4.1f*dp);
            p.setColor(0xff182125); c.drawArc(dst,183,174,false,p);
            p.setStrokeWidth(2.55f*dp);
            for(int i=0;i<4;i++) {
                p.setColor(i<hits?(hits==3?0xffffd55c:accent):0xff657675);
                c.drawArc(dst,185+43*i,40,false,p);
            }
        }
        float hw=Math.min(bounds.width()*.5f-2*dp,Math.max(21*dp,caption*1.21f));
        float edge=dp*.7f;
        dst.set(cx-hw,bt-caption,cx+hw,bt-edge);
        p.setStyle(Paint.Style.FILL);p.setColor(selected?0xff764318:0xff142834);
        c.drawRoundRect(dst,caption*.42f,caption*.42f,p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp);
        p.setColor(selected||pressed?0xfffeee96:enabled?accent:0xff78888c);
        c.drawRoundRect(dst,caption*.42f,caption*.42f,p);
    }
    @Override public void setAlpha(int alpha){}
    @Override public void setColorFilter(ColorFilter filter){}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
