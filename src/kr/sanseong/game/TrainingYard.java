package kr.sanseong.game;

import android.graphics.*;
import android.os.SystemClock;
import android.view.*;
import android.widget.*;

import static kr.sanseong.game.CommandScreen.*;

/** A short rehearsal of a real fourth hit. The preview never runs the mission or writes a checkpoint. */
final class TrainingYard {
    private final CommandScreen s;
    private final WarPainter artist;
    private final ImageButton[] portraits=new ImageButton[Battle.HERO_NAMES.length];
    private TextView title,skill,description;
    private Button choose;
    private DrillView scene;
    private ScrollView scroller;
    private HorizontalScrollView faceScroll;
    private boolean shortNames,wideAction;

    TrainingYard(CommandScreen screen) {
        s=screen;
        // A pending battlefield owns its brushes exclusively until the worker returns them.
        artist=s.painter!=null?s.painter:new WarPainter(s.host);
    }

    void show(FrameLayout scrim) {
        int width=Math.min(882,s.widthDp()-14),height=Math.min(389,s.heightDp()-12);
        boolean small=height<297 || width<657 || s.getResources().getConfiguration().fontScale>1.15f;
        int pad=small?5:10,side=small?48:63;
        LinearLayout card=s.stack(false);
        s.pad(card,pad,pad,pad,pad);
        card.setBackground(s.panel(0xff102831,0xffd8a450,10));
        scrim.addView(card,s.bounded(width,height,Gravity.CENTER));
        LinearLayout body=s.stack(true);
        s.grow(card,body,1);
        scene=new DrillView();
        scene.setBackground(s.panel(0xff302116,0xff735731,7));
        scene.setClipToOutline(true);
        scene.setOnClickListener(v->scene.reset());
        scene.setFocusable(true);
        int inner=width-2*pad;
        int artWidth=Math.max(0,Math.min(Math.round(inner*.61f),inner-(small?192:245)));
        body.addView(scene,s.lp(artWidth,FULL));
        s.gap(body,small?8:17);
        LinearLayout details=s.stack(false);
        details.setGravity(Gravity.CENTER_VERTICAL);
        s.grow(body,details,1);
        title=s.label("",small?17:22,GOLD,true);
        details.addView(title,s.lp(FULL,WRAP));
        s.gap(details,small?4:10);
        skill=s.label("",small?14:17,MINT,true);
        details.addView(skill,s.lp(FULL,WRAP));
        s.gap(details,small?4:9);
        scroller=new ScrollView(s.host);
        description=s.label("",small?13:16,WHITE,false);
        description.setLineSpacing(s.dp(2),1.1f);
        scroller.addView(description);
        details.addView(scroller,s.lp(FULL,WRAP));
        s.pad(details,0,1,small?3:12,1);

        s.gap(card,pad);
        LinearLayout strip=s.stack(true);strip.setGravity(Gravity.CENTER_VERTICAL);
        card.addView(strip,s.lp(FULL,side));
        int rest=inner-(portraits.length*(side+2))-4;
        shortNames=rest<180;
        LinearLayout faces=strip;
        if(rest<112) {
            faceScroll=new HorizontalScrollView(s.host);
            faceScroll.setHorizontalScrollBarEnabled(false);
            faces=s.stack(true);faceScroll.addView(faces);
            strip.addView(faceScroll,s.lp(inner-116,FULL));
            rest=112;
        }
        for(int i=0;i<portraits.length;i++) {
            final int id=i;
            ImageButton portrait=portraits[i]=new ImageButton(s.host);
            portrait.setScaleType(ImageView.ScaleType.CENTER_CROP);
            portrait.setImageBitmap(s.art.hero(s.host,i));
            portrait.setStateListAnimator(null);
            portrait.setClipToOutline(true);
            portrait.setContentDescription(Battle.HERO_NAMES[i]+" 시연"+(s.available(i)?"":", 합류 전"));
            portrait.setOnClickListener(v->{s.cues.play(Cues.TAP);select(id);});
            faces.addView(portrait,s.lp(side,side));s.gap(faces,2);
        }
        Button back=s.button(shortNames?"목록":"장수 목록",Art.IRON,s::back);
        back.setContentDescription("장수 목록으로 돌아가기");
        back.setTextSize(small?13:15);s.pad(back,1,0,1,0);
        int backWidth=Math.max(48,Math.min(123,rest*2/5));
        wideAction=rest-backWidth>=165;
        strip.addView(back,s.lp(backWidth,FULL));
        s.gap(strip,4);
        choose=s.button("",Art.RED,s::chooseDrill);
        choose.setTextSize(small?13:15);s.pad(choose,2,0,2,0);
        s.grow(strip,choose,1);
        select(s.drillType);
    }

    private void select(int hero) {
        s.drillType=hero;
        String name=Battle.HERO_NAMES[hero];
        title.setText(name+"  ·  "+Battle.HERO_ROLE[hero]);
        skill.setText("4타  "+Battle.HERO_SKILL[hero]);
        description.setText(Battle.HERO_HINTS[hero]);
        scroller.scrollTo(0,0);
        for(int i=0;i<portraits.length;i++) {
            ImageButton item=portraits[i];
            item.setSelected(i==hero);
            item.setBackground(s.panel(i==hero?GOLD:0xff182e34,i==hero?GOLD:0xff506465,6));
            int inset=i==hero?3:1;
            s.pad(item,inset,inset,inset,inset);
            item.setAlpha(i==hero?1f:s.available(i)?.91f:.62f);
        }
        boolean open=s.available(hero);
        String role=s.pendingAlly<0?"장수":s.editAlly?"부장":"주장";
        String action=shortNames?"선택":role+" 선택";
        if(faceScroll!=null)faceScroll.post(()->{
            ImageButton focus=portraits[s.drillType];
            faceScroll.scrollTo(focus.getLeft()-(faceScroll.getWidth()-focus.getWidth())/2,0);
        });
        String unlock=open?"":s.unlockHint(hero);
        choose.setText(open?action:wideAction?unlock+" 시 합류":unlock);
        choose.setContentDescription(open?name+" "+role+" 선택":name+" 잠김, "+unlock+" 시 합류");
        s.disabled(choose,open);
        scene.setContentDescription(name+" "+Battle.HERO_SKILL[hero]+" 다시 보기");
        scene.reset();
    }

    private final class DrillView extends View {
        final Bitmap yard=s.art.training(s.host);
        final Paint replay=new Paint(Paint.ANTI_ALIAS_FLAG);
        final String label="다시 보기";
        final float badgeWidth;
        Battle drill;
        long last;
        boolean accent;
        DrillView() {
            super(s.host);
            replay.setTextSize(13*getResources().getDisplayMetrics().scaledDensity);
            replay.setTextAlign(Paint.Align.CENTER);
            replay.setTypeface(Typeface.DEFAULT_BOLD);
            badgeWidth=replay.measureText(label)+s.dp(24);
        }
        void reset() {
            drill=Battle.demonstration(s.drillType);
            artist.prepareDrill(drill);
            last=0;accent=false;
            invalidate();
        }
        @Override protected void onDraw(Canvas canvas) {
            if(s.sheet!=Sheet.DRILL || drill==null)return;
            int w=getWidth(),h=getHeight();
            long now=SystemClock.uptimeMillis();
            if(!s.asleep && last!=0 && drill.time<1.94f) {
                float dt=Math.min(.085f,(now-last)/1000f);
                // Hold on the skill long enough to see its victims and the status it applies.
                drill.update(dt*(drill.time>.41f && drill.time<.94f?.47f:1));
            }
            last=now;
            if(!accent && drill.hero.hits==0) {
                accent=true;
                s.cues.talent(drill.heroType,480);
            }
            s.art.cover(canvas,yard,w,h,.5f);
            float scale=Math.min(w/269f,h/159f);
            int save=canvas.save();
            canvas.translate(w*.5f-134*scale,h*.61f-88*scale);
            canvas.scale(scale,scale);
            artist.drawDrill(canvas,drill,scale);
            canvas.restoreToCount(save);
            if(drill.time>=1.94f) {
                float right=w-s.dp(6),top=s.dp(6),bottom=top+replay.getTextSize()+s.dp(11);
                replay.setColor(0xee102831);
                canvas.drawRoundRect(right-badgeWidth,top,right,bottom,s.dp(6),s.dp(6),replay);
                replay.setColor(WHITE);
                canvas.drawText(label,right-badgeWidth*.5f,(top+bottom-replay.ascent()-replay.descent())*.5f,replay);
            } else if(!s.asleep)postInvalidateOnAnimation();
        }
    }
}
