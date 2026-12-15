package kr.sanseong.game;

import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import static kr.sanseong.game.CommandScreen.*;

/** Browse the 8 illustrated entries on each front. The live mission never advances here. */
final class Bestiary {
    private final CommandScreen s;
    private final WarPainter painter;
    private final Button[] fronts=new Button[Battle.STAGES.length];
    private final Face[] units=new Face[Battle.TROOP_TYPES+1];
    private final Bitmap paths;
    private final Rect source=new Rect();
    private final RectF target=new RectF();
    private final Paint brush=new Paint(Paint.FILTER_BITMAP_FLAG);
    private final String[] bossTraits={"화살 피해를 줄입니다.","주기적으로 질주합니다.",
            "북을 쳐서 주변 적의 행군을 재촉합니다.","체력이 절반 아래로 내려가면 돌진합니다."};
    private final String[] bossTips={"갑옷을 뚫는 진지를 사거리 안에 두세요.","돌풍을 돌진에 맞춰 쓰세요.",
            "봉화로 무리를 멈추고 대장을 누르세요.","체력이 반으로 줄 때 불비를 부르세요."};
    private boolean tiny,small,captions;
    private TextView name,where,stats,trait,tip;
    private View scene;
    private ScrollView text;
    private float elapsed;
    private long last;

    Bestiary(CommandScreen screen) {
        s=screen;
        painter=new WarPainter(s.host);
        paths=s.art.wildpaths(s.host);
    }
    void show(FrameLayout root) {
        int w=Math.min(s.widthDp()-12,965),h=Math.min(s.heightDp()-10,438);
        float font=s.getResources().getConfiguration().fontScale;
        tiny=w<599 || h<286;
        small=tiny || w<726 || h<356 || font>1.18f;
        captions=h>=348 && w>=635 && font<1.32f;
        int gap=tiny?4:small?6:10,side=captions?85:tiny?48:60;
        LinearLayout card=s.stack(false);s.pad(card,gap,3,gap,gap);
        card.setBackground(s.panel(0xff112a32,0xffd9af60,9));
        root.addView(card,s.bounded(w,h,Gravity.CENTER));
        LinearLayout head=s.stack(true);
        if(w>=536) {
            TextView title=s.label("적 도감",small?17:22,GOLD,true);s.pad(title,5,0,0,0);
            head.addView(title,s.lp(tiny?84:118,FULL));
        }
        for(int i=0;i<fronts.length;i++) {
            final int front=i;
            Button tab=fronts[i]=s.button(Battle.STAGES[i].faction,Art.IRON,()->select(front,s.bookEntry));
            tab.setContentDescription(Battle.STAGES[i].faction+" 전선 도감");
            tab.setTextSize(small?13:16);s.pad(tab,1,0,1,0);s.grow(head,tab,1);s.gap(head,3);
        }
        s.gap(head,gap);
        Button done=s.button(s.page==Page.FIELD?"정찰 복귀":"완료",Art.RED,s::back);
        s.pad(done,1,0,1,0);done.setTextSize(small?13:16);head.addView(done,s.lp(small?86:124,FULL));
        card.addView(head,s.lp(FULL,48));s.gap(card,gap/2);
        LinearLayout main=s.stack(true);
        s.grow(card,main,1);
        scene=new View(s.host){
            @Override protected void onDraw(Canvas c) {drawMarch(c,getWidth(),getHeight());}
        };
        scene.setClipToOutline(true);scene.setBackground(s.panel(Art.INK,0,8));
        int wide=Math.min(Math.round(w*.45f),Math.round(1.24f*(h-side-48-3*gap)));
        main.addView(scene,s.lp(wide,FULL));s.gap(main,small?8:18);
        text=new ScrollView(s.host);text.setFillViewport(true);
        s.grow(main,text,1);
        LinearLayout notes=s.stack(false);notes.setGravity(Gravity.CENTER_VERTICAL);
        s.pad(notes,0,1,gap,1);text.addView(notes);
        name=label(notes,small?18:24,GOLD,true);
        name.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        where=label(notes,small?13:16,WHITE,true);
        stats=label(notes,small?13:15,MUTED,false);
        s.gap(notes,gap);
        trait=label(notes,small?13:17,WHITE,false);
        s.gap(notes,gap);
        tip=label(notes,small?13:16,MINT,true);
        s.gap(card,gap);
        LinearLayout bottom=s.stack(true);
        for(int i=0;i<units.length;i++) {
            if(i!=0)s.gap(bottom,tiny?2:5);
            units[i]=new Face(i);
            s.grow(bottom,units[i],1);
        }
        card.addView(bottom,s.lp(FULL,side));
        select(s.bookFront,s.bookEntry);
    }
    private TextView label(LinearLayout line,int size,int color,boolean bold) {
        TextView t=s.label("",size,color,bold);t.setLineSpacing(s.dp(tiny?1:3),1);
        line.addView(t,s.lp(FULL,WRAP));
        return t;
    }
    private int kind(int index) { return index==Battle.TROOP_TYPES?3:index; }
    private void select(int front,int index) {
        s.bookFront=front;s.bookEntry=index;
        boolean inner=index==Battle.TROOP_TYPES;
        int type=kind(index);
        for(int i=0;i<fronts.length;i++) {
            Button tab=fronts[i];
            tab.setSelected(front==i);tab.setTextColor(i==front?0xff402114:WHITE);
            tab.setBackground(s.art.fieldPlate(i==front?Art.PAPER:Art.IRON));
        }
        Battle b=s.page==Page.FIELD && s.battle!=null && front==s.chapter?s.battle:null;
        boolean same=b!=null && (type!=3 || (b.lord!=null)==inner);
        int appearance=same?b.firstAppearance(type,b.wave+1):-1;
        boolean local=appearance>=1;
        if(!local) {
            Battle.Mode mode=inner?Battle.Mode.SIEGE:type==Battle.BEAST?Battle.Mode.PINCER:Battle.Mode.CAMPAIGN;
            b=new Battle(front,0,mode);
            b.shortcuts(s.lineup);
            appearance=b.firstAppearance(type,1);
        }
        for(int i=0;i<units.length;i++) {
            String caption=i==Battle.TROOP_TYPES?"내성 대장":i==3?"대장":b.enemyName(i);
            Face face=units[i];
            face.setSelected(i==index);
            face.caption=captions?caption:"";
            face.setContentDescription((kind(i)==3?(i==3?Battle.STAGES[front]:Battle.RINGS[front]).bossName:caption)+" 상세 보기");
            face.invalidate();
        }
        String label=type==3?b.stage.bossName:b.enemyName(type);
        name.setText(label);
        String location=b.mode.title+"  ·  "+b.stage.region+"  ·  "+appearance+"차";
        where.setText(location);
        int health=(int)Math.ceil(b.health(type,appearance));
        stats.setText("체력 "+health+"  ·  처치 군량 +"+Battle.bounty(type));
        String notes;
        if(type==3) {
            trait.setText(inner?b.lord.summary:bossTraits[front]);
            notes=inner?b.lord.hint:front==0?b.counter(3):bossTips[front];
        } else {
            String[] info=b.scoutTip(type).split("\n");
            trait.setText(info[0]);notes=info[1];
        }
        tip.setText("대응  ·  "+notes);
        text.scrollTo(0,0);
        painter.prepareEntry(front,type,inner);
        scene.setContentDescription(label+" 이동 동작");
        last=0;elapsed=0;
        scene.invalidate();
    }
    private void drawMarch(Canvas c,int w,int h) {
        if(s.sheet!=Sheet.BESTIARY || w<=0 || h<=0)return;
        long now=SystemClock.uptimeMillis();
        if(!s.asleep && last!=0)elapsed+=Math.min(.12f,(now-last)/1000f);
        last=now;
        int front=s.bookFront,index=s.bookEntry,type=kind(index),size=paths.getWidth()/2;
        int x=front%2*size,y=front/2*size;
        source.set(x+2,y+2,x+size-2,y+size-2);
        float edge=Math.max(w,h),left=(w-edge)*.5f,top=(h-edge)*.76f;
        target.set(left,top,left+edge,top+edge);
        c.drawBitmap(paths,source,target,brush);
        float scale=Math.min(h/(type==3?112f:82f),w/105f);
        c.save();c.translate(w*.5f,h*.76f);c.scale(scale,scale);
        painter.drawEntry(c,front,type,index==Battle.TROOP_TYPES,scale,elapsed);
        c.restore();
        if(!s.asleep)scene.postInvalidateDelayed(46);
    }
    private final class Face extends Button {
        private final int index;
        private final RectF area=new RectF();
        private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
        String caption="";
        Face(int entry) {
            super(s.host);
            index=entry;
            setStateListAnimator(null);setBackground(null);setMinWidth(0);setMinimumWidth(0);
            setAllCaps(false);s.pad(this,0,0,0,0);
            setIncludeFontPadding(false);setTextSize(13);
            ink.setTextAlign(Paint.Align.CENTER);ink.setTextSize(getTextSize());ink.setTypeface(Typeface.DEFAULT_BOLD);
            setOnClickListener(v->{s.cues.play(Cues.TAP);select(s.bookFront,index);});
        }
        @Override protected void onDraw(Canvas c) {
            float bottom=getHeight()-(captions?getLineHeight()+s.dp(2):0);
            area.set(0,0,getWidth(),getHeight());
            brush.setColor(isSelected()?0xff176556:0xff1b3741);
            c.drawRoundRect(area,s.dp(6),s.dp(6),brush);
            area.set(0,s.dp(2),getWidth(),bottom);
            s.art.drawScout(c,s.bookFront,kind(index),index==Battle.TROOP_TYPES,area);
            if(isSelected() || isPressed() || isFocused()) {
                int inset=s.dp(1);
                area.set(inset,inset,getWidth()-inset,getHeight()-inset);
                brush.setColor(GOLD);brush.setStyle(Paint.Style.STROKE);brush.setStrokeWidth(s.dp(2));
                c.drawRoundRect(area,s.dp(5),s.dp(5),brush);
                brush.setStyle(Paint.Style.FILL);
            }
            if(captions) {
                ink.setColor(isSelected()?GOLD:WHITE);
                c.drawText(caption,getWidth()*.5f,getHeight()-s.dp(3)-ink.descent(),ink);
            }
        }
    }
}
