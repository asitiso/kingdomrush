package kr.sanseong.game;

import android.graphics.*;
import android.view.*;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.TextView;
import static kr.sanseong.game.CommandScreen.*;

/** Four native hit targets share the same illustrated terrain and route geometry. */
final class CampaignMap extends FrameLayout {
    private static final float[] U={.355f,.751f,.65f,.242f}, V={.632f,.762f,.375f,.248f};
    private final CommandScreen s;
    private final Bitmap terrain;
    private final Fort[] pins=new Fort[Battle.STAGES.length];
    private final Paint image=new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Paint trail=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path route=new Path();
    private final RectF bounds=new RectF();
    private final float[] x=new float[4],y=new float[4];
    private final DashPathEffect dashes;
    private final android.widget.LinearLayout total;
    private final Button back,flip,lineup;
    private final boolean stories;

    CampaignMap(CommandScreen screen) {
        super(screen.host);
        s=screen; stories=s.mode.sideStory();
        terrain=stories?s.art.sideMap(s.host):s.art.map(s.host);
        setWillNotDraw(false);
        dashes=new DashPathEffect(new float[]{s.dp(3),s.dp(6)},0);
        trail.setStyle(Paint.Style.STROKE);
        trail.setStrokeCap(Paint.Cap.ROUND);
        back=s.button("‹  뒤로",Art.IRON,()->s.go(Page.TITLE));
        back.setContentDescription("이전 화면");
        s.pad(back,4,0,4,0);
        back.setTextSize(13);
        addView(back,s.bounded(65,48,Gravity.TOP|Gravity.START));
        boolean tight=s.widthDp()<680 || s.getResources().getConfiguration().fontScale>1.15f;
        flip=s.button(stories?"본편":"외전",Art.JADE,s::flipCampaign);
        flip.setContentDescription(stories?"본편 지도":"외전 지도, 호송전과 야습전");
        s.pad(flip,2,0,2,0); flip.setTextSize(tight?13:15);
        if(!tight) {
            flip.setCompoundDrawablePadding(s.dp(3));
            flip.setCompoundDrawablesRelative(s.art.badge(stories?Art.STAR:Art.MOON,s.dp(21)),null,null,null);
        }
        if(s.stars(0)>0)addView(flip,s.bounded(tight?59:85,48,Gravity.TOP|Gravity.START));
        int stars=0, seals=0, flags=0, rings=0;
        for(int i=0;i<pins.length;i++) {
            stars+=s.stars(i);
            if(s.conquered(i)) seals++;
            if(s.defended(i)>0) flags++;
            if(s.siegeBest(i)>0) rings++;
            pins[i]=new Fort(i);
            addView(pins[i],s.bounded(WRAP,WRAP,Gravity.TOP|Gravity.START));
        }
        total=s.stack(true); total.setGravity(Gravity.CENTER);
        total.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        if(s.widthDp()>=610 || flip.getParent()==null) {
            if(stories)tally(Art.MOON,s.sideCount(),8);
            else tally(Art.STAR,stars,12);
            s.gap(total,4);
        }
        TextView book=s.label("전공록 ›",13,WHITE,true);
        book.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        total.addView(book,s.lp(WRAP,WRAP));
        total.setMinimumHeight(s.dp(48));
        total.setFocusable(true);
        total.setOnClickListener(v->{s.cues.play(Cues.TAP);s.go(Page.RECORDS);});
        total.setBackground(s.art.fieldPlate((stories?s.sideComplete():s.allHonors())?Art.RED:Art.JADE));
        total.setContentDescription(stories?"전공록, 외전 "+s.sideCount()+"곳 완료":"전공록, 별 "+stars+"개, 결전 인장 "+seals+"개, 수비 깃발 "+flags+"개, 내성 "+rings+"곳");
        s.pad(total,10,2,12,2);
        addView(total,s.bounded(WRAP,WRAP,Gravity.TOP|Gravity.END));
        boolean narrow=tight || s.widthDp()<890 || s.compact();
        lineup=s.button(narrow?"진지":"진지 편성",Art.RED,s::openLineup);
        lineup.setTextSize(narrow?13:15);
        lineup.setContentDescription("진지 편성, 진지 10종 시연과 빠른 건설 변경");
        s.pad(lineup,3,0,3,0);
        if(!narrow) {
            lineup.setCompoundDrawablePadding(s.dp(3));
            lineup.setCompoundDrawablesRelative(s.art.mark(Art.Mark.GATE,s.dp(25)),null,null,null);
        }
        FrameLayout.LayoutParams lp=s.bounded(narrow?59:116,48,Gravity.BOTTOM|Gravity.START);
        lp.bottomMargin=Math.max(s.dp(4),s.gestureBottom-s.dp(13));
        lp.leftMargin=s.dp(6);
        addView(lineup,lp);
    }
    private void tally(int emblem,int count,int max) {
        TextView t=s.label(count+"/"+max,13,GOLD,true);
        t.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        t.setCompoundDrawablesRelative(s.art.badge(emblem,s.dp(21)),null,null,null);
        t.setCompoundDrawablePadding(s.dp(2));
        total.addView(t,s.lp(WRAP,WRAP));
    }
    @Override protected void onMeasure(int widthSpec,int heightSpec) {
        super.onMeasure(widthSpec,heightSpec);
        int w=getMeasuredWidth(),h=getMeasuredHeight();
        int pw=Math.min(Math.max(s.dp(102),Math.round(w*.30f)),s.dp(145));
        int ph=Math.max(s.dp(62),Math.min(s.dp(136),Math.round(h*.325f)));
        pw=Math.min(pw,Math.max(s.dp(48),Math.round(w*.4f)));
        for(Fort pin:pins) pin.measure(MeasureSpec.makeMeasureSpec(pw,MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(ph,MeasureSpec.EXACTLY));
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b) {
        int w=r-l,h=b-t,e=s.dp(6);
        // Limit the crop on very tall or wide phones to keep all four clearings on land.
        float mw=Math.max(w,Math.min(w*1.31f,h*1.5f));
        float mh=Math.max(h,Math.min(h*1.19f,w/1.5f));
        bounds.set((w-mw)/2,(h-mh)/2,(w+mw)/2,(h+mh)/2);
        int pw=pins[0].getMeasuredWidth(),ph=pins[0].getMeasuredHeight();
        int bx=back.getMeasuredWidth(),by=back.getMeasuredHeight();
        int tw=total.getMeasuredWidth(),th=total.getMeasuredHeight();
        back.layout(e,e,e+bx,e+by);
        if(flip.getParent()!=null) {
            int left=e+bx+s.dp(2);
            flip.layout(left,e,left+flip.getMeasuredWidth(),e+by);
            bx+=s.dp(2)+flip.getMeasuredWidth();
        }
        int top=e;
        total.layout(w-e-tw,top,w-e,top+th);
        int base=h-((LayoutParams)lineup.getLayoutParams()).bottomMargin;
        lineup.layout(e,base-lineup.getMeasuredHeight(),e+lineup.getMeasuredWidth(),base);
        for(int i=0;i<pins.length;i++) {
            float cx=U[i]*mw+bounds.left,cy=V[i]*mh+bounds.top;
            int x0=Math.max(e,Math.min(w-pw-e,Math.round(cx-pw*.5f)));
            int y0=Math.max(e,Math.min(h-ph-e,Math.round(cy-ph*.52f)));
            // Leave clean corridors around the top controls and between the two northern & southern rows.
            int seam=Math.round(h*.535f);
            if(i==3) {
                if(x0<e+bx) y0=Math.max(y0,Math.min(seam-ph,by+e));
                y0=Math.min(y0,seam-ph);
            }
            if(i==2) y0=Math.min(Math.max(y0,e+th+s.dp(7)),Math.round(h*.57f)-ph);
            if(i==0) y0=Math.max(y0,seam);
            if(i==1) y0=Math.max(y0,Math.round(h*.57f));
            y0=Math.max(0,Math.min(h-ph,y0));
            pins[i].layout(x0,y0,x0+pw,y0+ph);
            x[i]=x0+pw*.5f; y[i]=y0+ph*.59f;
        }
    }
    @Override protected void onDraw(Canvas c) {
        c.drawBitmap(terrain,null,bounds,image);
        for(int i=1;i<pins.length;i++) {
            route.rewind(); route.moveTo(x[i-1],y[i-1]);
            float midX=(x[i]+x[i-1])*.5f,midY=(y[i]+y[i-1])*.5f;
            if(i==2) midX+=getWidth()*.135f;
            else midY+=getHeight()*(i==1?.1f:-.11f);
            route.quadTo(midX,midY,x[i],y[i]);
            trail.setPathEffect(dashes); trail.setStrokeWidth(s.dp(4));
            trail.setColor(0xf3432515); c.drawPath(route,trail);
            trail.setStrokeWidth(s.dp(2)); trail.setColor(pins[i].locked?0xffdbd1b3:0xffffd658);
            c.drawPath(route,trail);
        }
    }
    private final class Fort extends Button {
        final boolean locked,selected;
        final int index;
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        final Rect src=new Rect();
        final RectF out=new RectF();
        final String caption;
        final int stars;
        final ColorMatrixColorFilter muted;
        final boolean sealed;
        Fort(int i) {
            super(s.host);
            index=i; locked=stories?s.stars(i)==0:i>s.unlocked(); selected=i==s.chapter;
            sealed=s.conquered(i);
            stars=s.stars(i);
            p.setTypeface(Typeface.create("sans-serif",Typeface.BOLD));
            p.setTextAlign(Paint.Align.CENTER);
            String faction=Battle.STAGES[i].faction;
            caption=faction;
            setContentDescription((i+1)+"전역 "+faction+" "+Battle.STAGES[i].region+
                    (locked?", 잠김":", 별 "+stars+"개")+(sealed?", 결전 완료":"")+(s.guardian(i)?", "+Battle.GUARDIANS[i]+" 문장":"")+
                    (s.defended(i)>0?", 협공 방어 성공, 성문 "+s.defended(i):"")+
                    (s.siegeBest(i)>0?", 포위전 성공, 성문 "+s.siegeBest(i):s.encircled(i)?", 포위전 열림":""));
            if(stories)setContentDescription((i+1)+"외전 "+faction+(locked?", 본편 전역 승리 필요":
                    ", 호송전 "+s.sideBest(i,Battle.Mode.CONVOY)+"짐, 야습전 성문 "+s.sideBest(i,Battle.Mode.NIGHT)));
            setSelected(selected); setFocusable(true); setStateListAnimator(null);
            setBackground(null); setPadding(0,0,0,0);
            int halfW=s.art.forts.getWidth()/2,halfH=s.art.forts.getHeight()/2;
            src.set((i%2)*halfW,(i/2)*halfH,(i%2+1)*halfW,(i/2+1)*halfH);
            ColorMatrix mat=new ColorMatrix(); mat.setSaturation(.22f);
            muted=new ColorMatrixColorFilter(mat);
            setOnClickListener(v->{
                if(stories && locked) {
                    s.cues.play(Cues.TAP); s.selectFront(index,Battle.Mode.CAMPAIGN); s.rebuild();
                } else if(index!=s.chapter) { s.cues.play(Cues.TAP); s.selectFront(index,s.mode); s.rebuild(); }
            });
        }
        @Override protected void onDraw(Canvas c) {
            float w=getWidth(),h=getHeight(),cx=w/2;
            float fs=android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP,13,
                    getResources().getDisplayMetrics());
            p.setTextSize(fs);
            float icon=Math.min(w*.94f,h-fs*.9f),base=h-fs*1.03f;
            p.setStyle(Paint.Style.FILL); p.setColor(0x752f2619);
            c.drawOval(cx-icon*.51f,base-icon*.24f,cx+icon*.51f,base+icon*.02f,p);
            if(selected || isFocused()) {
                p.setStyle(Paint.Style.STROKE);
                p.setColor(0xff64341c); p.setStrokeWidth(s.dp(5));
                c.drawOval(cx-icon*.5f,base-icon*.3f,cx+icon*.5f,base,p);
                p.setColor(0xffffdf56); p.setStrokeWidth(s.dp(3));
                c.drawOval(cx-icon*.5f,base-icon*.3f,cx+icon*.5f,base,p);
                p.setStyle(Paint.Style.FILL);
            }
            if(isPressed()) base+=s.dp(2);
            out.set(cx-icon*.5f,base-icon,cx+icon*.5f,base);
            p.setColor(0xffffffff); if(locked) p.setColorFilter(muted);
            c.drawBitmap(stories?s.art.posts(s.host):s.art.forts,src,out,p); p.setColorFilter(null);
            float pad=s.dp(5), name=p.measureText(caption), gap=s.dp(3);
            int count=locked?1:stories?2:3;
            float side=Math.max(s.dp(10),Math.min(s.dp(20),(w-name-2*pad-gap-s.dp(3))/count));
            float half=Math.min(w*.5f-s.dp(1),(name+gap+count*side)*.5f+pad);
            float bottom=h-s.dp(1),top=bottom-Math.max(s.dp(21),fs*1.45f);
            out.set(cx-half,top,cx+half,bottom);
            p.setColor(selected?0xff922e20:locked?0xff253337:0xff143c35);
            c.drawRoundRect(out,s.dp(6),s.dp(6),p);
            p.setStrokeWidth(s.dp(selected?2:1)); p.setStyle(Paint.Style.STROKE);
            p.setColor(selected?0xffffe47d:0xffe9be7d); c.drawRoundRect(out,s.dp(6),s.dp(6),p);
            p.setStyle(Paint.Style.FILL); p.setColor(locked?0xffeee7db:stars>0?0xffffdf7b:WHITE);
            float start=cx-half+pad;
            c.drawText(caption,start+name*.5f,(top+bottom-p.ascent()-p.descent())*.5f,p);
            if(stories) {
                if(locked)s.art.token(c,Art.LOCK,start+name+gap+.5f*side,(top+bottom)*.5f,side);
                else {
                    s.art.token(c,s.sideBest(index,Battle.Mode.CONVOY)>0?Art.BALE:Art.EMPTY,
                            start+name+gap+.5f*side,(top+bottom)*.5f,side);
                    s.art.token(c,s.sideBest(index,Battle.Mode.NIGHT)>0?Art.MOON:Art.EMPTY,
                            start+name+gap+1.5f*side,(top+bottom)*.5f,side);
                }
                return;
            }
            for(int i=0;i<count;i++) s.art.token(c,locked?Art.LOCK:i<stars?Art.STAR:Art.EMPTY,
                    start+name+gap+(i+.5f)*side,(top+bottom)*.5f,side*1.08f);
            if(s.siegeBest(index)>0)
                s.art.token(c,Art.INNER_SEAL,cx,Math.max(s.dp(13),base-icon*.91f),s.dp(25));
            if(sealed) {
                s.art.token(c,Art.SEAL,cx+icon*.39f,Math.max(s.dp(14),base-icon*.65f),s.dp(30));
            }
            if(s.defended(index)>0)
                s.art.token(c,Art.FLAG,cx-icon*.39f,Math.max(s.dp(14),base-icon*.65f),s.dp(28));
            if(s.guardian(index))
                s.art.token(c,Art.GUARDIAN+index,cx+icon*.35f,base-icon*.17f,Math.min(s.dp(28),icon*.37f));
        }
    }
}
