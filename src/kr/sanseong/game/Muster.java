package kr.sanseong.game;

import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;
import static kr.sanseong.game.CommandScreen.*;

/** A five-slot shortcut editor, with the live simulation and checkpoint kept out of practice. */
final class Muster {
    private final CommandScreen s;
    private final WarPainter artist;
    private final Tile[] library=new Tile[Battle.TOWER_NAMES.length], bar=new Tile[Battle.QUICK_COUNT];
    private final Button[] tiers=new Button[3];
    private TextView prompt,caption,info;
    private ScrollView notes;
    private Preview range;
    private boolean small,tiny;
    private int textSize;
    private static final String[] MATCH={"보병과 방패","기병 돌진","치료와 중장병","겹방패와 대장"};

    Muster(CommandScreen screen) {
        s=screen;
        // Never borrow brushes being used by the map loader.
        artist=s.painter==null?new WarPainter(s.host):s.painter;
    }
    void show(FrameLayout scrim) {
        int width=Math.min(964,s.widthDp()-12),height=Math.min(438,s.heightDp()-12);
        small=height<337 || width<685 || font()>1.18f;
        tiny=height<272 || width<554;
        textSize=small?13:15;
        int pad=tiny?4:small?7:11;
        LinearLayout card=s.stack(false); s.pad(card,pad,pad,pad,pad);
        card.setBackground(s.panel(0xff102932,0xffdfa95d,11));
        scrim.addView(card,s.bounded(width,height,Gravity.CENTER));
        LinearLayout top=s.stack(true); top.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(top,s.lp(FULL,48));
        TextView title=s.label(width<493?"진지":"진지 편성",small?17:23,WHITE,true);
        s.pad(title,small?3:8,0,0,0);s.single(title);
        if(width>=736) {
            title.setCompoundDrawablesRelative(s.art.mark(Art.Mark.GATE,s.dp(35)),null,null,null);
            title.setCompoundDrawablePadding(s.dp(7));
        }
        s.grow(top,title,1);
        int item=width<493?49:small?69:89;
        Button restore=action(width<493?"초기":"기본값",Art.IRON,()->{
            s.draft.reset();select(s.draft.get(0),0);changed("기본 편성");
        });
        restore.setContentDescription("기본 진지 5종으로 되돌리기");
        top.addView(restore,s.lp(item,48));s.gap(top,2);
        String faction=Battle.STAGES[s.chapter].faction;
        Button advice=action(width<493?"추천":faction+" 추천",Art.JADE,()->{
            s.draft=Battle.Lineup.suggested(s.chapter,s.mode);
            select(s.draft.get(s.chapter==1?2:1),0);
            changed(faction+" 추천");
            prompt.setText((small?"":faction+" "+s.mode.title+"  ·  ")+MATCH[s.chapter]+" 대비");
        });
        advice.setContentDescription(faction+" 전선 추천 편성, "+MATCH[s.chapter]+" 대비");
        top.addView(advice,s.lp(item+(width<493?8:small?30:45),48));s.gap(top,small?6:19);
        top.addView(action("취소",Art.IRON,()->s.finishLineup(false)),s.lp(item,48));s.gap(top,3);
        top.addView(action("완료",Art.RED,()->s.finishLineup(true)),s.lp(item+(tiny?6:24),48));
        s.gap(card,tiny?1:5);
        LinearLayout body=s.stack(true);
        s.grow(card,body,1);
        int leftWidth=Math.min(width-2*pad-158,Math.max(255,Math.round((width-2*pad)*(tiny?.535f:.563f))));
        int space=height-2*pad-48-(tiny?1:5);
        int line=Math.max(23,Math.round((small?19:24)*font())+6);
        int gap=tiny?2:small?4:7;
        int edge=Math.max(48,(space-line-gap)/3);
        int col=Math.max(48,(leftWidth-gap*4)/5);
        boolean compressed=col<74*font() || edge<69*font();
        LinearLayout libraryPane=s.stack(false);
        libraryPane.setGravity(Gravity.CENTER_VERTICAL);
        for(int row=0;row<2;row++) {
            LinearLayout strip=s.stack(true);
            s.grow(libraryPane,strip,1);
            for(int j=0;j<5;j++) {
                int type=row*5+j;
                Tile tile=library[type]=new Tile(type,false,compressed);
                if(j>0)s.gap(strip,gap);
                s.grow(strip,tile,1);
            }
            if(row==0)s.gap(libraryPane,gap);
        }
        prompt=s.label("",textSize,GOLD,true);s.single(prompt);
        prompt.setGravity(Gravity.CENTER);
        prompt.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        libraryPane.addView(prompt,s.lp(FULL,line));
        LinearLayout slots=s.stack(true);
        libraryPane.addView(slots,s.lp(FULL,edge));
        for(int j=0;j<bar.length;j++) {
            if(j>0)s.gap(slots,gap);
            s.grow(slots,bar[j]=new Tile(j,true,compressed),1);
        }
        int contentWidth=Math.max(leftWidth,5*48+4*gap);
        int contentHeight=Math.max(space,3*48+line+gap);
        if(contentHeight>space || contentWidth>leftWidth) {
            HorizontalScrollView outer=new HorizontalScrollView(s.host);
            ScrollView inner=new ScrollView(s.host);
            inner.addView(libraryPane,new FrameLayout.LayoutParams(s.dp(contentWidth),s.dp(contentHeight)));
            outer.addView(inner,new FrameLayout.LayoutParams(s.dp(contentWidth),FULL));
            body.addView(outer,s.lp(leftWidth,FULL));
        } else body.addView(libraryPane,s.lp(leftWidth,FULL));
        s.gap(body,tiny?6:small?9:16);
        LinearLayout detail=s.stack(false);s.grow(body,detail,1);
        range=new Preview();
        range.setClipToOutline(true);range.setBackground(s.panel(Art.INK,0,8));
        range.setFocusable(true);range.setOnClickListener(v->range.restart());
        int imageHeight=Math.min((int)(space*.60f),Math.max(63,space-48-Math.round(78*font())));
        detail.addView(range,s.lp(FULL,imageHeight));
        LinearLayout tabs=s.stack(true); detail.addView(tabs,s.lp(FULL,48));
        for(int i=0;i<tiers.length;i++) {
            final int style=i;
            if(i>0)s.gap(tabs,2);
            tiers[i]=action("",Art.IRON,()->select(s.trialType,style));
            s.grow(tabs,tiers[i],1);
        }
        notes=new ScrollView(s.host);
        LinearLayout copy=s.stack(false);
        s.pad(copy,3,1,3,1);
        caption=s.label("",small?14:18,GOLD,true);
        info=s.label("",textSize,WHITE,false);
        info.setLineSpacing(s.dp(2),1.04f);
        copy.addView(caption,s.lp(FULL,WRAP));s.gap(copy,small?2:5);
        copy.addView(info,s.lp(FULL,WRAP));
        notes.addView(copy);s.grow(detail,notes,1);
        select(s.trialType,s.trialStance);
    }

    private float font() {return s.getResources().getConfiguration().fontScale;}
    private Button action(String text,int style,Runnable run) {
        Button b=s.button(text,style,run);s.pad(b,1,0,1,0);
        b.setTextSize(textSize);
        return b;
    }
    private void select(int kind,int style) {
        s.trialType=kind; s.trialStance=style;
        int slot=s.draft.slot(kind);
        String title=Battle.TOWER_NAMES[kind],name=style==0?title:style==1?Battle.SPECIAL[kind]:Battle.ALTERNATE[kind];
        int stage=style==0?1:3;
        for(int i=0;i<3;i++) {
            String label=i==0?"기본":i==1?"3단계":"전환";
            tiers[i].setText(label);
            tiers[i].setSelected(style==i);
            tiers[i].setContentDescription(title+" "+(i==0?"1단계":i==1?"3단계 "+Battle.SPECIAL[kind]:
                    "3단계 전환 "+Battle.ALTERNATE[kind])+" 시연");
            tiers[i].setTextColor(style==i?0xff372216:WHITE);
            tiers[i].setBackground(s.art.fieldPlate(style==i?Art.PAPER:Art.IRON));
        }
        range.restart();
        Battle.Tower tower=range.drill.towers[0];
        String base="군량 "+Battle.BUILD_COST[kind];
        String distance=(kind==Battle.CAMP?"배치 ":"사거리 ")+(int)Battle.range(kind,stage);
        String stats="공격력 "+Math.round(tower.power());
        String hint=style==0?Battle.TEACHING[kind]:style==1?Battle.SPECIAL_HINT[kind]:Battle.ALTERNATE_HINT[kind];
        caption.setText(title+"  ·  "+(style==0?base:name));
        info.setText(hint+"\n"+stats+"  ·  "+distance);
        notes.scrollTo(0,0);
        prompt.setText(slot<0?title+" 넣을 칸을 아래에서 선택":(small?"":"빠른 건설  ·  ")+(slot+1)+"번 "+title+"  ·  위치 바꾸기");
        for(Tile tile:library)tile.refresh();
        for(Tile tile:bar)tile.refresh();
    }
    private void changed(String text) {
        for(Tile tile:library)tile.refresh();
        for(Tile tile:bar)tile.refresh();
        prompt.setText(text+"  ·  완료로 저장");
    }

    private final class Tile extends Button {
        final int id;
        final boolean shortcut,compressed;
        final RectF frame=new RectF();
        final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
        final String number;
        LinearGradient wash;
        int type;
        Tile(int index,boolean quick,boolean dense) {
            super(s.host);
            id=index;shortcut=quick;compressed=dense;
            setAllCaps(false);setMinWidth(0);setMinimumWidth(0);setMinHeight(0);setMinimumHeight(0);
            setBackground(null);setStateListAnimator(null);setPadding(0,0,0,0);
            number=String.valueOf(quick?index+1:Battle.BUILD_COST[index]);
            setTextSize(13);
            ink.setTextSize(getTextSize());
            ink.setTypeface(Typeface.DEFAULT_BOLD);ink.setTextAlign(Paint.Align.CENTER);
            setOnClickListener(v->{
                s.cues.play(Cues.TAP);
                if(!shortcut)select(id,0);
                else {
                    if(s.draft.put(id,s.trialType))changed((id+1)+"번에 "+Battle.TOWER_NAMES[s.trialType]);
                    else select(type,0);
                }
            });
        }
        void refresh() {
            type=shortcut?s.draft.get(id):id;
            int slot=s.draft.slot(type);
            setSelected(type==s.trialType);
            String name=Battle.TOWER_NAMES[type];
            setContentDescription(shortcut?"빠른 건설 "+(id+1)+"번 "+name+", "+Battle.TOWER_NAMES[s.trialType]+" 배치":
                    name+" 군량 "+Battle.BUILD_COST[type]+(slot>=0?", 빠른 건설 "+(slot+1)+"번":"")+", 시연 보기");
            invalidate();
        }
        @Override protected void onSizeChanged(int w,int h,int oldWidth,int oldHeight) {
            wash=new LinearGradient(0,0,0,Math.max(1,h),shortcut?0xff29605b:0xff294958,
                    shortcut?0xff123839:0xff122733,Shader.TileMode.CLAMP);
        }
        @Override protected void onDraw(Canvas c) {
            boolean bright=isPressed() || isFocused() || isSelected();
            float w=getWidth(),h=getHeight(),d=s.dp(1),r=s.dp(small?6:9);
            int slot=s.draft.slot(type);
            ink.setStyle(Paint.Style.FILL);
            ink.setColor(0xff69442c);
            if(!bright)ink.setShader(wash);
            c.drawRoundRect(d,d,w-d,h-d,r,r,ink);
            ink.setShader(null);ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(bright?2*d:d);
            ink.setColor(bright?0xffffcf70:shortcut?0xff74ceac:0xff52717b);
            c.drawRoundRect(d,d,w-d,h-d,r,r,ink);
            ink.setStyle(Paint.Style.FILL);
            String name=Battle.TOWER_NAMES[type];
            if(w<ink.measureText(name)+d*3 && type==2)name="쇠사슬";
            boolean showText=h>=s.dp(68) && w>=ink.measureText(name)+d*3;
            float bottom=h-(showText?ink.getTextSize()*1.25f+s.dp(3):s.dp(3));
            float size=Math.min(w-s.dp(5),bottom-s.dp(4));
            float x=(w-size)*.5f;
            frame.set(x,bottom-size,x+size,bottom);
            artist.drawPiece(c,WarPainter.towerPiece(type,1),frame);
            if(showText) {
                ink.setColor(WHITE);
                c.drawText(name,w*.5f,h-s.dp(4)-ink.descent(),ink);
            }
            if(shortcut || !compressed) {
                boolean order=shortcut;
                String value=number;
                float radius=ink.getTextSize()*.63f,tag=Math.max(2*radius,ink.measureText(value)+s.dp(6));
                ink.setColor(order?0xff096053:0xf4112930);
                c.drawRoundRect(d,d,d+tag,d+2*radius,r,r,ink);
                ink.setColor(order?0xffaeffe3:GOLD);
                c.drawText(value,d+.5f*tag,d+radius-.5f*(ink.ascent()+ink.descent()),ink);
            }
            if(!shortcut && slot>=0) {
                float badge=s.dp(compressed?13:17);
                s.art.token(c,Art.CHECK,w-badge*.59f,badge*.65f,badge);
            }
        }
    }

    private final class Preview extends View {
        final Bitmap yard=s.art.training(s.host);
        Battle drill;
        long last;
        Preview() {super(s.host);}
        void restart() {
            drill=Battle.practice(s.trialType,s.trialStance);
            artist.preparePractice(drill);
            setContentDescription(Battle.TOWER_NAMES[s.trialType]+" 공격 다시 보기");
            last=0;invalidate();
        }
        @Override protected void onDraw(Canvas c) {
            if(drill==null || s.sheet!=Sheet.LINEUP)return;
            long now=SystemClock.uptimeMillis();
            if(!s.asleep && last!=0) {
                float dt=Math.min(.08f,(now-last)/1000f);
                if(drill.time>3.35f)restart();
                else drill.update(dt*(drill.time>.31f && drill.time<.73f?.52f:1));
            }
            last=now;
            float w=getWidth(),h=getHeight();
            s.art.cover(c,yard,(int)w,(int)h,.5f);
            int save=c.save();
            boolean shortStrip=w/h>2.45f;
            float scale=Math.min(w/245,h/(shortStrip?126:151));
            c.translate(w*.5f-120*scale,h*.5f-(shortStrip?82:76)*scale);c.scale(scale,scale);
            artist.drawPractice(c,drill,scale);
            c.restoreToCount(save);
            if(!s.asleep)postInvalidateOnAnimation();
        }
    }
}
