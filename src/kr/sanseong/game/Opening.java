package kr.sanseong.game;

import android.graphics.*;
import android.view.*;
import android.widget.*;
import static kr.sanseong.game.CommandScreen.*;

/** Inspect a proposed opening on the actual map before spending any grain. */
final class Opening {
    private final CommandScreen s;
    private final Battle live;
    private final Battle.Lineup recommended;
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF icon=new RectF();
    private Battle plan;
    private LinearLayout bill;
    private Button commit,custom,advice;
    private TextView remainder;
    private View preview;
    private int row;
    private boolean compact;
    Opening(CommandScreen screen) {
        s=screen;live=s.battle;
        recommended=Battle.Lineup.suggested(live.stageIndex,live.mode);
    }

    void show(FrameLayout scrim) {
        int w=Math.min(1060,s.widthDp()-12),h=Math.min(434,s.heightDp()-10);
        compact=w<695 || h<325 || s.getResources().getConfiguration().fontScale>1.15f;
        int margin=compact?4:9,side=compact?179:256;
        LinearLayout frame=s.stack(true);
        frame.setBackground(s.panel(0xff112a32,0xffd9af60,9));
        s.pad(frame,margin,margin,margin,margin);
        scrim.addView(frame,s.bounded(w,h,Gravity.CENTER));
        LinearLayout scene=s.stack(false);
        s.grow(frame,scene,1);
        LinearLayout head=s.stack(true);
        String title=w<540?"배치":w<679?"첫 배치":live.stage.region+"  ·  첫 배치";
        TextView name=s.label(title,compact?16:20,GOLD,true);
        s.pad(name,5,0,2,0);s.single(name);
        s.grow(head,name,1);
        advice=button("추천",Art.JADE,()->choose(true));
        custom=button("내 편성",Art.IRON,()->choose(false));
        head.addView(advice,s.lp(compact?64:97,48));s.gap(head,3);
        head.addView(custom,s.lp(compact?76:101,48));s.gap(head,compact?2:6);
        scene.addView(head,s.lp(FULL,48));
        preview=new View(s.host) {
            @Override protected void onDraw(Canvas canvas) { drawMap(canvas,getWidth(),getHeight()); }
        };
        preview.setBackground(s.panel(0xff152723,0xff775731,6));preview.setClipToOutline(true);
        s.grow(scene,preview,1);
        if(h>=300) {
            TextView tip=s.label("내 편성은 유지됩니다. 첫 공세 전에는 전액 회수할 수 있습니다.",13,MUTED,false);
            s.pad(tip,5,4,3,0);tip.setGravity(Gravity.CENTER);
            scene.addView(tip,s.lp(FULL,WRAP));
        }
        s.gap(frame,compact?5:11);
        LinearLayout account=s.stack(false);
        frame.addView(account,s.lp(side,FULL));
        LinearLayout header=s.stack(true);header.setGravity(Gravity.CENTER_VERTICAL);
        s.grow(header,s.label("건설 비용",compact?14:18,GOLD,true),1);
        header.addView(button("취소",Art.IRON,s::back),s.lp(compact?56:78,48));
        account.addView(header,s.lp(FULL,48));
        bill=s.stack(false);bill.setGravity(Gravity.CENTER_VERTICAL);
        ScrollView list=new ScrollView(s.host);list.setFillViewport(true);list.addView(bill);
        s.grow(account,list,1);
        row=Math.max(23,Math.min(51,(h-margin*2-130)/Battle.QUICK_COUNT));
        remainder=s.label("",compact?13:16,MINT,true);
        remainder.setGravity(Gravity.CENTER);remainder.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        account.addView(remainder,s.lp(FULL,compact?29:39));
        commit=button("",Art.RED,()->s.commitOpening(live,plan));
        account.addView(commit,s.lp(FULL,48));
        choose(s.useRecommended);
    }
    private Button button(String title,int style,Runnable action) {
        Button item=s.button(title,style,action);
        s.pad(item,1,0,1,0);item.setTextSize(compact?13:16);
        return item;
    }
    private void choose(boolean useAdvice) {
        s.useRecommended=useAdvice;
        for(Button b:new Button[]{advice,custom}) {
            boolean selected=(b==advice)==useAdvice;
            b.setSelected(selected);b.setTextColor(selected?0xff432514:WHITE);
            b.setBackground(s.art.fieldPlate(selected?Art.PAPER:Art.IRON));
        }
        plan=live.opening(useAdvice?recommended:s.lineup);
        bill.removeAllViews();
        if(plan==null) {s.disabled(commit,false);commit.setText("배치 불가");remainder.setText("군량 부족");return;}
        s.disabled(commit,true);
        StringBuilder descriptions=new StringBuilder();
        for(int pad:Battle.OPENING_PADS) {
            Battle.Tower tower=plan.towers[pad];
            if(tower==null)continue;
            int kind=tower.type,cost=Battle.BUILD_COST[kind];
            String name=Battle.TOWER_NAMES[kind];
            LinearLayout line=s.stack(true);line.setGravity(Gravity.CENTER_VERTICAL);
            if((bill.getChildCount()&1)==0)line.setBackgroundColor(0x14a2d7cd);
            TextView number=s.label(String.valueOf(pad+1),compact?13:15,GOLD,true);
            number.setGravity(Gravity.CENTER);
            line.addView(number,s.lp(compact?21:29,FULL));
            View portrait=new View(s.host) {
                @Override protected void onDraw(Canvas c) {
                    icon.set(1,1,getWidth()-1,getHeight()-1);
                    s.painter.drawPiece(c,WarPainter.towerPiece(kind,1),icon);
                }
            };
            line.addView(portrait,s.lp(row,row));s.gap(line,compact?3:8);
            s.grow(line,s.label(name,compact?13:16,WHITE,true),1);
            TextView price=s.label(""+cost,compact?13:16,GOLD,false);s.pad(price,0,0,6,0);
            line.addView(price,s.lp(WRAP,FULL));
            String description=(pad+1)+"번 터 "+name+" 군량 "+cost;
            line.setContentDescription(description);
            descriptions.append(description).append(". ");
            bill.addView(line,s.lp(FULL,row));
        }
        int total=live.gold-plan.gold;
        String next="군량 "+live.gold+" → "+plan.gold;
        remainder.setText(next);
        commit.setText(total+" 사용 · "+bill.getChildCount()+"곳 건설");
        commit.setContentDescription("첫 배치 확정, 군량 "+total+" 사용, 남은 군량 "+plan.gold);
        preview.setContentDescription(descriptions+"첫 공세 전에는 전액 회수할 수 있습니다.");
        preview.invalidate();
    }
    private void drawMap(Canvas c,int w,int h) {
        if(plan==null || w==0 || h==0)return;
        float scale=Math.min(w/954f,h/446f);
        float x=w/2f-480*scale,y=h/2f-220*scale;
        c.save();c.translate(x,y);c.scale(scale,scale);
        s.painter.drawBackdrop(c,plan.mapIndex(),-x/scale,-y/scale,(w-x)/scale,(h-y)/scale);
        s.painter.draw(c,plan,-1,-1,null,0,scale);
        ink.setTextAlign(Paint.Align.CENTER);ink.setTypeface(Typeface.DEFAULT_BOLD);
        ink.setTextSize(Math.max(17,s.dp(13)/scale));
        for(int pad:Battle.OPENING_PADS) {
            Battle.Tower t=plan.towers[pad];
            if(t==null)continue;
            float radius=ink.getTextSize()*.73f,px=t.x,py=t.y+radius*.48f;
            ink.setColor(0xff513118);c.drawCircle(px,py,radius+2/scale,ink);
            ink.setColor(GOLD);c.drawCircle(px,py,radius+1/scale,ink);
            ink.setColor(0xff113733);c.drawCircle(px,py,radius-1/scale,ink);
            ink.setColor(0xffffed99);
            c.drawText(""+(pad+1),px,py-(ink.ascent()+ink.descent())/2,ink);
        }
        c.restore();
    }
}
