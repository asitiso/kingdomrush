package kr.sanseong.game;

import android.os.SystemClock;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.InsetDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.View;
import android.widget.*;
import static kr.sanseong.game.CommandScreen.*;
import static kr.sanseong.game.CommandScreen.Order;

/** The field fills the screen. Corner commands leave the route open; site orders follow the selected plot. */
final class BattleHud {
    final CommandScreen s;
    WarBoard board;
    private WarBoard.AccessPads padAccess;
    private FrameLayout field;
    private LinearLayout leftOrders, siteMenu, stats, clock;
    private FrameLayout waveOrder;
    private TextView siteName;
    private LinearLayout commands;
    private TextView health, money, waves, message;
    private OrderMedallion signalReady,heroReady,allyReady;
    private Button speed,cameraButton,scoutEntry;
    private Battle.Enemy gateThreat, pressedOutside;
    private final FieldCamera.Outside outside=new FieldCamera.Outside();
    private int signalCount=-1;
    private int gateSignalCount;
    private int targetKind=-1;
    private String enemyName(int kind) {
        return s.battle.enemyName(kind);
    }
    private boolean scoutOpen;
    private int scoutRoutes;
    private int previewTower=-1,lastZoomPercent=-1;
    private boolean comparing, narrowPreview;
    private boolean cameraHome;
    private LinearLayout scoutCard,scoutRows;
    private TextView scoutTitle,scoutHint;
    private Button scoutClose,deploy,briefing,focusButton;
    private int inspecting;
    private Battle.Enemy focusShown;
    private int lastInRange=-1;
    private boolean showTarget;
    private int previewKind=-1;
    private String previewTitle,shortPreviewTitle,previewCounter;
    private int fullPreviewWidth,shortPreviewWidth;
    private static final int CLOSE=Battle.TOWER_NAMES.length, EDIT=CLOSE+1;
    private final Button[] choices=new Button[EDIT+1];
    private Button marchButton;
    private int hintBand,hintCenter;
    private final Paint awardText=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint awardShade=new Paint(Paint.ANTI_ALIAS_FLAG);
    private int payout,lastReceipt;
    private long lastAward;
    private String earned;
    private Drawable grainIcon;
    private int buttonBottom,entryWidth;
    private BossBanner bossBanner;
    private Battle.Phase pressedPhase, pressedScout;
    private static final int COUNTER_WINDOW=-2;
    private int previousAid=-1,previousCart=-1;
    private boolean confirmSell;
    private int prevLives=-1,prevGold=-1,prevWave=-1,prevRemaining=-1,prevCooldown=-1;
    private Battle.Phase previousPhase;
    private String previousMessage="";
    BattleHud(CommandScreen screen) {
        s=screen;
        awardText.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        awardShade.setColor(0xec382815);
    }
    // Only the simulation issues these gains. Buying or selling in the same frame
    // cannot mask a delivery or cause a refund to look like a combat reward.
    private void receiveGrain(int amount) {
        if(amount<=0)return;
        long now=SystemClock.uptimeMillis();
        payout=earned!=null && now-lastAward<365?payout+amount:amount;
        lastAward=now;
        earned="+"+payout;
    }
    void drawGrain(Canvas c) {
        if(earned==null || s.sheet!=Sheet.NONE || stats==null)return;
        long dt=SystemClock.uptimeMillis()-lastAward;
        if(dt>=885) { earned=null; return; }
        float width=awardText.measureText(earned);
        int icon=grainIcon.getIntrinsicWidth(),gap=s.dp(3);
        float h=Math.max(awardText.getTextSize()*1.30f,icon+gap);
        float w=width+icon+gap*4;
        float left=stats.getRight()+gap,center=stats.getY()+stats.getHeight()*.5f;
        float stop=clock.getX()-gap;
        if(bossBanner.getVisibility()==View.VISIBLE && bossBanner.getY()<stats.getBottom())
            stop=Math.min(stop,bossBanner.getX()-gap);
        if(left+w>stop) {
            // Fall below the count when the top row is shared with a commander.
            if(bossBanner.getVisibility()==View.VISIBLE && bossBanner.getY()>=stats.getBottom())return;
            left=stats.getX()+money.getX()+(money.getWidth()-w)*.5f;
            center=stats.getBottom()+h*.5f+gap;
        }
        float opacity=Math.min(1,(885-dt)/245f);
        center+=gap*Math.max(0,1-dt/155f);
        float y=center-h*.5f;
        awardShade.setAlpha(Math.round(230*opacity));
        awardText.setAlpha(Math.round(255*opacity));
        grainIcon.setAlpha(Math.round(255*opacity));
        c.drawRoundRect(left,y,left+w,y+h,h*.4f,h*.4f,awardShade);
        int l=Math.round(left+gap),t=Math.round(center-icon*.5f);
        grainIcon.setBounds(l,t,l+icon,t+icon);
        grainIcon.draw(c);
        c.drawText(earned,l+icon+gap,center-(awardText.ascent()+awardText.descent())*.5f,awardText);
    }
    void detach() {
        if(board!=null) { board.stop(); board=null; }
        padAccess=null; field=null; siteMenu=null; leftOrders=null; waveOrder=null;
        commands=null; previousPhase=null; previousMessage="";
        earned=null; payout=0; lastAward=0;
        prevGold=prevLives=prevWave=prevRemaining=prevCooldown=-1;
        confirmSell=false; comparing=false; scoutOpen=false; previewTower=-1; lastZoomPercent=-1;
        gateThreat=pressedOutside=null; outside.clear(); signalCount=-1;
        cameraButton=null; marchButton=null; signalReady=heroReady=allyReady=null; scoutCard=null; scoutRows=null;
        briefing=focusButton=deploy=null; previewKind=-1;
        focusShown=null; lastInRange=-1; showTarget=false;
        bossBanner=null; stats=clock=null; pressedPhase=pressedScout=null; previousAid=-1;
    }
    void show() {
        lastReceipt=s.battle.gainedGrain();
        field=new FrameLayout(s.host);
        // A pinch begun on the map keeps both fingers, even when the second lands on a HUD button.
        field.setMotionEventSplittingEnabled(false);
        s.safe.addView(field,new FrameLayout.LayoutParams(FULL,FULL));
        board=new WarBoard(this);
        field.addView(board,new FrameLayout.LayoutParams(FULL,FULL));
        padAccess=board.new AccessPads();
        field.addView(padAccess,new FrameLayout.LayoutParams(FULL,FULL));

        LinearLayout top=stats=s.stack(true); top.setGravity(Gravity.CENTER_VERTICAL);
        top.setBackground(s.panel(0xef1a302e,0xff8c7757,8)); s.pad(top,7,0,8,0);
        corner(top,WRAP,32,Gravity.TOP|Gravity.START);
        if(s.widthDp()>760 && s.getResources().getConfiguration().fontScale<=1.2f) {
            TextView title=s.label(s.battle.stage.region,14,GOLD,true);
            top.addView(title,s.lp(WRAP,FULL)); s.gap(top,7);
        }
        health=stat(top,Art.Mark.GATE,MINT); s.gap(top,8);
        money=stat(top,Art.Mark.STORES,GOLD); s.gap(top,8);
        waves=stat(top,Art.Mark.WAVE,WHITE);
        awardText.setTextSize(money.getTextSize());
        awardText.setColor(0xffffe38a);
        grainIcon=s.art.mark(Art.Mark.STORES,s.dp(s.compact()?16:19));
        clock=s.stack(true);
        corner(clock,WRAP,48,Gravity.TOP|Gravity.END);
        cameraButton=fieldButton("확대",Art.IRON,this::toggleCamera);
        cameraButton.setTextSize(13); s.pad(cameraButton,3,0,3,0);
        clock.addView(cameraButton,s.lp(52,48)); s.gap(clock,2);
        speed=fieldButton(s.fast?"2×":"1×",Art.IRON,()->{
            s.fast=!s.fast; s.prefs.edit().putBoolean("fast",s.fast).apply();
            speed.setText(s.fast?"2×":"1×"); speed.setContentDescription(s.fast?"전투 속도 두 배":"전투 속도 한 배");
        });
        speed.setContentDescription(s.fast?"전투 속도 두 배":"전투 속도 한 배");
        clock.addView(speed,s.lp(48,48)); s.gap(clock,2);
        Button pause=fieldButton("",Art.IRON,s::pause); pause.setContentDescription("잠시 멈춤");
        setSymbol(pause,Art.Mark.PAUSE);
        clock.addView(pause,s.lp(48,48));
        bossBanner=new BossBanner();
        corner(bossBanner,s.compact()?148:177,48,Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        bossBanner.setVisibility(View.GONE);

        leftOrders=s.stack(true);
        corner(leftOrders,WRAP,orderHeight(),Gravity.BOTTOM|Gravity.START);
        // Drags begin above the home gesture. Keep even the centre of a tap well clear of it.
        FrameLayout.LayoutParams strip=(FrameLayout.LayoutParams)leftOrders.getLayoutParams();
        strip.bottomMargin=orderMargin();
        strip.leftMargin=s.dp(8);
        waveOrder=new FrameLayout(s.host);
        corner(waveOrder,WRAP,48,Gravity.BOTTOM|Gravity.END);
        buttonBottom=Math.max(s.dp(5),s.gestureBottom-s.dp(s.compact()?17:10));
        ((FrameLayout.LayoutParams)waveOrder.getLayoutParams()).bottomMargin=buttonBottom;
        marchButton=fieldButton("공세 시작",Art.RED,this::waveAction);
        marchButton.setOnTouchListener((v,event)->{
            if(event.getActionMasked()==MotionEvent.ACTION_DOWN) {
                pressedPhase=s.battle.phase;
                pressedOutside=gateThreat==null?outside.lead:null;
            } else if(event.getActionMasked()==MotionEvent.ACTION_CANCEL) {
                pressedPhase=null; pressedOutside=null;
            }
            return false;
        });
        marchButton.setTextSize(s.compact()?13:14);
        s.pad(marchButton,4,0,4,0);
        int marchWidth=s.compact()?92:104;
        int scoutWidth=s.widthDp()<490?56:65;
        entryWidth=s.dp(marchWidth+scoutWidth+7)+rightInset();
        waveOrder.addView(marchButton,s.bounded(marchWidth,48,Gravity.CENTER));
        scoutEntry=fieldButton("정찰",Art.IRON,()->{
            Battle.Phase phase=pressedScout; pressedScout=null;
            if(phase!=null && phase!=s.battle.phase)return;
            if(s.battle.phase==Battle.Phase.WAVE) requestAid(); else toggleScout();
        });
        // If a wave ends under the player's thumb, don't open scouting on release.
        scoutEntry.setOnTouchListener((v,event)->{
            if(event.getActionMasked()==MotionEvent.ACTION_DOWN)pressedScout=s.battle.phase;
            else if(event.getActionMasked()==MotionEvent.ACTION_CANCEL)pressedScout=null;
            return false;
        });
        scoutEntry.setTextSize(13); s.pad(scoutEntry,4,0,4,0);
        FrameLayout.LayoutParams entry=s.bounded(scoutWidth,48,Gravity.BOTTOM|Gravity.END);
        entry.rightMargin=s.dp(marchWidth+7)+rightInset(); entry.bottomMargin=buttonBottom;
        field.addView(scoutEntry,entry);
        message=s.label("",13,WHITE,false); message.setMaxLines(2);
        message.setGravity(Gravity.CENTER); message.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        message.setBackground(s.panel(0xe51b2a28,0xbd9a865d,9)); s.pad(message,8,3,8,3);
        FrameLayout.LayoutParams note=s.bounded(WRAP,WRAP,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
        int leftSpace=orderCount()*(orderWidth()+2)+10, rightSpace=marchWidth+scoutWidth+14;
        rightSpace+=Math.round(rightInset()/s.getResources().getDisplayMetrics().density);
        int free=s.widthDp()-leftSpace-rightSpace;
        hintBand=s.dp(Math.min(340,Math.max(0,free)));
        hintCenter=s.dp(Math.abs(leftSpace-rightSpace))*(leftSpace>=rightSpace?1:-1)/2;
        field.addView(message,note);
        briefing=fieldButton("",Art.IRON,()->{
            if(s.sheet==Sheet.NONE && !s.asleep && !scoutOpen && s.selectedPad<0 && s.order==Order.NONE) {
                if(previewKind==OPENING)s.openOpening(); else toggleScout();
            }
        });
        briefing.setTextSize(13); briefing.setCompoundDrawablePadding(s.dp(4));
        briefing.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
        s.pad(briefing,6,0,8,0);
        briefing.setVisibility(View.GONE);
        FrameLayout.LayoutParams brief=s.bounded(WRAP,48,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
        brief.bottomMargin=buttonBottom;
        field.addView(briefing,brief);
        focusButton=fieldButton("",Art.RED,()->designate(focusShown,false));
        focusButton.setVisibility(View.GONE);
        focusButton.setTextSize(13);
        focusButton.setCompoundDrawablePadding(s.dp(3));
        s.pad(focusButton,5,0,5,0);
        FrameLayout.LayoutParams focusPlace=s.bounded(WRAP,48,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
        focusPlace.bottomMargin=buttonBottom;
        field.addView(focusButton,focusPlace);
        focusButton.setTranslationX(hintCenter);

        siteMenu=s.stack(false); s.pad(siteMenu,5,3,5,3);
        siteMenu.setClickable(true);
        siteMenu.setFocusable(false);
        siteMenu.setBaselineAligned(false);
        android.graphics.drawable.GradientDrawable trim=new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0xfa214744,0xfa102531});
        trim.setStroke(s.dp(1),0xffddb26d); trim.setCornerRadius(s.dp(10));
        siteMenu.setBackground(trim);
        siteMenu.setElevation(s.dp(4));
        siteName=s.label("",13,GOLD,true); s.pad(siteName,5,0,3,0); siteName.setMaxWidth(s.dp(s.widthDp()-24));
        siteName.setMaxLines(2); siteName.setEllipsize(android.text.TextUtils.TruncateAt.END);
        siteMenu.addView(siteName,s.lp(FULL,WRAP));
        commands=s.stack(true);
        siteMenu.addView(commands,s.lp(FULL,s.compact()?57:62));
        field.addView(siteMenu,new FrameLayout.LayoutParams(WRAP,WRAP));
        siteMenu.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->positionSiteMenu());
        field.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->{
            if(r-l!=or-ol || b-t!=ob-ot) positionFieldControls();
        });
        createScoutCard();
        populate(); sync(true);
    }
    private final class BossBanner extends Button {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        final android.graphics.RectF portrait=new android.graphics.RectF();
        int percent=-1, guards=-1;
        boolean rush,halted,following,zoomed,sealed;
        String title;
        BossBanner() {
            super(s.host);
            setStateListAnimator(null); setBackground(null); setAllCaps(false); setPadding(0,0,0,0);
            setTextSize(13);
            setOnClickListener(v->{
                Battle.Enemy boss=s.battle.boss();
                if(boss==null) return;
                s.cues.play(Cues.TAP);
                if(s.selectedPad>=0 || s.order!=Order.NONE) clearCommand();
                s.camera.showBoss(boss);
                refresh(boss);
                board.cameraChanged();
            });
            setOnLongClickListener(v->{
                designate(s.battle.boss());
                return true;
            });
            paint.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        }
        void refresh(Battle.Enemy boss) {
            if(boss==null) {
                if(getVisibility()!=GONE) setVisibility(GONE);
                percent=-1; return;
            }
            if(getVisibility()!=VISIBLE) {
                setVisibility(VISIBLE);
                announceForAccessibility(s.battle.stage.bossName+" 등장");
                if(s.sheet==Sheet.NONE) s.cues.play(Cues.MARCH);
            }
            int next=(int)Math.ceil(100*boss.hp/boss.maxHp);
            boolean now=s.battle.charging(boss);
            boolean stopped=s.battle.boarStunned(boss);
            boolean zoom=s.camera.zoom()>FieldCamera.MIN_ZOOM;
            if(next!=percent || rush!=now || guards!=boss.wards || halted!=stopped || sealed!=(boss.muted>0) ||
                    following!=s.camera.following() || zoomed!=zoom) {
                following=s.camera.following(); zoomed=zoom;
                setSelected(following);
                rush=now; guards=boss.wards; halted=stopped;
                Battle.Lord lord=s.battle.lord;
                sealed=boss.muted>0;
                String state=sealed?"기술 봉인":rush?"돌진 중":halted?"돌진 중단":lord==Battle.Lord.WATER?"주위 회복":
                        lord==Battle.Lord.SUN?"방패 "+guards+"겹":s.chapter==0?"화살 저항":s.chapter==2?"행군 가속":"";
                title=s.battle.stage.bossName;
                if(sealed)title="기술 봉인";
                else if(lord==null && rush)title=s.chapter==1?"기병장 돌진":"충차 돌진";
                else if(lord!=null && rush)title=lord==Battle.Lord.TIGER?"백호 질주":"무리 돌진";
                else if(halted)title="돌진 중단";
                else if(guards>0)title="방패 "+guards+"겹";
                percent=next;
                setContentDescription(s.battle.stage.bossName+" 체력 "+percent+"퍼센트, "+(following?"추적 중, 누르면 해제":zoomed?"위치 보기, 대장 추적":"위치 보기")+
                        (state.isEmpty()?"":", "+state)+", 길게 누르면 집중 공격 또는 해제");
                invalidate();
            }
            int space=field.getWidth()-stats.getWidth()-s.dp(171)-rightInset();
            int w=Math.min(s.dp(s.compact()?148:177),space);
            boolean second=w<s.dp(117);
            int available=second?s.dp(148):w;
            if(getLayoutParams().width!=available) {
                android.view.ViewGroup.LayoutParams lp=getLayoutParams(); lp.width=available; setLayoutParams(lp);
            }
            float left=second?s.dp(5):clearPosition(available);
            setTranslationX(left-(field.getWidth()-available)*.5f);
            setTranslationY(second?s.dp(32):0);
        }
        private float clearPosition(int width) {
            int start=stats.getRight()+s.dp(5), end=field.getWidth()-s.dp(165)-width-rightInset();
            if(end<=start) return start;
            // Never dodge the player's finger. A moving target may cross behind the
            // banner, but keeping it still is more important during a touch.
            if(isPressed() || (following && getWidth()==width)) return Math.max(start,Math.min(end,getX()));
            float ideal=(field.getWidth()-width)*.5f;
            float best=start,score=Float.MAX_VALUE;
            float scale=s.camera.scale();
            // The banner should settle once on a clear strip, not chase passing troops.
            boolean keep=getWidth()==width && getX()>=start && getX()<=end;
            for(int k=0;k<=10;k++) {
                float left=start+(end-start)*k*.1f;
                float penalty=Math.abs(left-ideal)*.4f;
                if(keep && Math.abs(left-getX())<2)penalty-=s.dp(14);
                penalty+=heroCover(s.battle.hero,left,width,scale);
                if(s.battle.ally!=null)penalty+=heroCover(s.battle.ally,left,width,scale);
                for(int i=0;i<s.battle.stage.pads.length;i++) {
                    float[] pad=s.battle.stage.pads[i];
                    float base=board.screenY(pad[1]),x=board.screenX(pad[0]);
                    float roof=base-scale*(s.battle.towers[i]==null?14:64);
                    if(base<0 || roof>s.dp(46)) continue;
                    float cover=Math.min(x+s.dp(20),left+width)-Math.max(x-s.dp(20),left);
                    if(cover>0) penalty+=cover*(base<=s.dp(54)?12:3);
                }
                if(penalty<score) { best=left; score=penalty; }
            }
            return best;
        }
        private float heroCover(Battle.Hero player,float left,float width,float scale) {
            float x=board.screenX(player.x),y=board.screenY(player.y);
            if(y<0 || y-60*scale>=s.dp(46))return 0;
            float cover=Math.min(x+scale*30,left+width)-Math.max(x-scale*30,left);
            return Math.max(0,cover)*7;
        }
        @Override protected void onDraw(Canvas c) {
            if(title==null || percent<0) return;
            float y=getHeight()*.44f,w=getWidth(),d=s.dp(36),end=w-s.dp(9);
            float t=y-s.dp(17),b=y+s.dp(17);
            paint.setColor(isPressed()||isFocused()?0xff713023:rush?0xfa882a17:0xf52c1b24);
            paint.setStyle(Paint.Style.FILL); c.drawRoundRect(1,t,w-1,b,s.dp(9),s.dp(9),paint);
            paint.setColor(following?MINT:0xffffbe6b); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(s.dp(1));
            c.drawRoundRect(1,t,w-1,b,s.dp(9),s.dp(9),paint);
            portrait.set(s.dp(3),t+s.dp(2),d,b-s.dp(2));
            s.art.drawScout(c,s.chapter,3,s.battle.lord!=null,portrait);
            paint.setStyle(Paint.Style.FILL); paint.setTextSize(getTextSize());
            paint.setColor(WHITE);
            float x=d+s.dp(2);
            if(following) {
                float dot=s.dp(4),cx=end-dot,cy=y-s.dp(4);
                paint.setColor(MINT); paint.setStyle(Paint.Style.STROKE); paint.setStrokeWidth(s.dp(1));
                c.drawCircle(cx,cy,dot,paint);
                paint.setStyle(Paint.Style.FILL); c.drawCircle(cx,cy,dot*.46f,paint);
                end-=s.dp(12); paint.setColor(WHITE);
            }
            if(paint.measureText(title)<end-x) c.drawText(title,x,y-s.dp(3)-(paint.ascent()+paint.descent())*.5f,paint);
            else c.drawText(rush?"돌진":"대장",x,y-s.dp(3)-(paint.ascent()+paint.descent())*.5f,paint);
            paint.setColor(0xff663732);
            c.drawRoundRect(x,b-s.dp(8),end,b-s.dp(4),s.dp(2),s.dp(2),paint);
            paint.setColor(percent<=25?0xffffbe5a:0xfff35636);
            c.drawRoundRect(x,b-s.dp(8),x+(end-x)*percent/100,b-s.dp(4),s.dp(2),s.dp(2),paint);
        }
    }
    private void toggleCamera() {
        if(s.camera.atHome()) {
            s.camera.pinch(field.getWidth()*.5f,field.getHeight()*.5f,
                    field.getWidth()*.5f,field.getHeight()*.5f,1.6f);
            if(s.selectedPad<0 && !scoutOpen && s.order==Order.NONE && s.camera.followCart(s.battle.wagon))
                s.hint("수레 추적 중  ·  전장을 끌면 해제");
        } else s.camera.reset();
        positionFieldControls(); board.invalidate();
    }
    void sitesMoved() { if(padAccess!=null)padAccess.placeSites(); }
    void positionFieldControls() {
        if(board==null || field==null) return;
        positionSiteMenu();
        positionScoutCard();
        if(padAccess!=null && !field.isInLayout()) padAccess.requestLayout();
        placeBriefing(); placeFocus();
        int percent=Math.round(s.camera.zoom()*100);
        boolean home=s.camera.atHome();
        if(cameraButton!=null && (percent!=lastZoomPercent || home!=cameraHome)) {
            if(home && (lastZoomPercent<0 || !cameraHome)) setSymbol(cameraButton,Art.Mark.ZOOM);
            else if(!home && (lastZoomPercent<0 || cameraHome)) {
                cameraButton.setForeground(null);
                cameraButton.setTextColor(WHITE);
            }
            if(!home) cameraButton.setText(s.getResources().getConfiguration().fontScale>1.12f?"전체":percent+"%\n전체");
            cameraButton.setContentDescription("전장 배율 "+percent+"퍼센트, "+(home?"확대":"전체 보기"));
            cameraHome=home; lastZoomPercent=percent;
        }
    }
    void beginCameraGesture() {
        if(s.selectedPad>=0 || s.order!=Order.NONE || scoutOpen) clearCommand();
    }
    boolean scouting() { return scoutOpen; }
    private String breachMessage;
    private int breachPath;
    void recallBreach(Battle lost) {
        if(lost.breachRoad<0 || lost.breachRoad>=lost.stage.roads.length || lost.lastBreach().isEmpty())return;
        breachMessage="지난 돌파"+(shortHints()?"\n":"  ·  ")+lost.lastBreach();
        breachPath=1<<lost.breachRoad;
        s.hint(breachMessage);
    }
    int scoutRoutes() {
        if(scoutOpen)return scoutRoutes;
        return breachMessage!=null && breachMessage.equals(s.notice)?breachPath:0;
    }
    Drawable enemyBadge(Battle b,int kind,int side) {
        Drawable icon=new Drawable() {
            final RectF rect=new RectF();
            @Override public void draw(Canvas c) {
                rect.set(getBounds()); s.art.drawScout(c,b.stageIndex,kind,b.lord!=null,rect);
            }
            @Override public void setAlpha(int value) {}
            @Override public void setColorFilter(ColorFilter filter) {}
            @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
        };
        icon.setBounds(0,0,side,side);
        return icon;
    }
    private static boolean covers(View v,float x,float y) {
        return v!=null && v.getVisibility()==View.VISIBLE && x>=v.getX() && y>=v.getY()
                && x<v.getX()+v.getWidth() && y<v.getY()+v.getHeight();
    }
    boolean overControls(float x,float y) {
        return y>=field.getHeight()-Math.max(s.gestureBottom,s.dp(4)) || covers(briefing,x,y) ||
                covers(focusButton,x,y) ||
                covers(leftOrders,x,y) || covers(waveOrder,x,y) || covers(scoutEntry,x,y) ||
                covers(clock,x,y) || covers(stats,x,y) || covers(bossBanner,x,y);
    }
    void designate(Battle.Enemy unit) { designate(unit,true); }
    private void designate(Battle.Enemy unit,boolean sound) {
        Battle b=s.battle;
        if(unit==null || s.asleep || s.sheet!=Sheet.NONE || !b.designate(unit))return;
        if(sound)s.cues.play(b.focused()==null?Cues.TAP:Cues.FOCUS);
        if(s.order!=Order.NONE || s.selectedPad>=0)clearCommand();
        s.notice=null;
        sync(true);
        if(b.focused()==null)s.hint("집중 공격 해제");
        else {
            String name=unit.kind==3?b.stage.bossName:b.enemyName(unit.kind);
            board.announceForAccessibility(name+" 집중 공격");
        }
    }
    private void showFocus(Battle b,int inRange,boolean show) {
        Battle.Enemy target=b.focused();
        if(focusShown!=target || lastInRange!=inRange) {
            focusShown=target;lastInRange=inRange;
            if(target!=null) {
                String name=target.kind==3?b.stage.bossName:b.enemyName(target.kind);
                boolean small=hintBand<s.dp(155) || 2*focusButton.getLineHeight()>s.dp(47) ||
                        focusButton.getPaint().measureText(name+"  ×")+s.dp(60)>hintBand;
                String detail=inRange==0?"사거리 밖":"집중 공격";
                String title=small?detail:name+"  ×\n"+detail;
                int side=small?26:36;
                int need=(int)Math.ceil(focusButton.getPaint().measureText(detail));
                if(!small)need=Math.max(need,(int)Math.ceil(focusButton.getPaint().measureText(name+"  ×")));
                boolean portrait=need+s.dp(side+21)<=hintBand;
        focusButton.getLayoutParams().width=Math.min(hintBand,need+s.dp((portrait?side:0)+30));
                focusButton.setCompoundDrawablesRelative(portrait?enemyBadge(b,target.kind,s.dp(side)):null,null,null,null);
                focusButton.setContentDescription(name+" 집중 공격, "+(inRange==0?"사거리 밖":"공격 가능 "+inRange+"곳")+", 누르면 해제");
                focusButton.setText(title);
            }
        }
        showTarget=show && target!=null && hintBand>=s.dp(99);
        placeFocus();
    }
    private void placeFocus() {
        if(focusButton==null)return;
        if(showTarget && s.order==Order.NONE && s.selectedPad<0) {
            int width=focusButton.getLayoutParams().width;
            int top=field.getHeight()-buttonBottom-s.dp(48);
            float mid=field.getWidth()*.5f+hintCenter;
            int gap=s.dp(18);
            float shift=(hintBand-width)*.5f;
            for(int i=0;i<3;i++) {
                float offset=i==0?0:i==1?-shift:shift;
                if(plotClearance(Math.round(mid+offset-width*.5f),top,width,s.dp(48))<gap)continue;
                focusButton.setTranslationX(hintCenter+offset);
                focusButton.setVisibility(View.VISIBLE);
                return;
            }
        }
        focusButton.setVisibility(View.GONE);
    }
    Battle.Enemy gateThreat() { return gateThreat; }
    void selectHero(Battle.Hero hero) { setOrder(hero==s.battle.hero?Order.HERO:Order.ALLY); }
    Battle.Hero movingOfficer() {
        return s.order==Order.HERO?s.battle.hero:s.order==Order.ALLY?s.battle.ally:null;
    }
    private void focusGateThreat() {
        Battle.Enemy threat=s.battle.gateThreat();
        if(threat==null) return;
        boolean signal=s.order==Order.SIGNAL;
        if(s.selectedPad>=0) clearCommand();
        float[][] route=s.battle.stage.path;
        float[] gate=route[route.length-1];
        s.camera.focus((threat.x+gate[0])*.5f,(threat.y+gate[1])*.5f-14);
        board.cameraChanged();
        if(signal) point(threat.x,threat.y,-1);
    }
    private void waveAction() {
        Battle.Phase pressed=pressedPhase; pressedPhase=null;
        if(pressed!=null && s.battle.phase!=pressed) return;
        if(s.battle.phase==Battle.Phase.WAVE) {
            // A coming gate alert must never turn a camera tap into a beacon cast.
            Battle.Enemy target=pressed==null?(gateThreat==null?outside.lead:null):pressedOutside;
            pressedOutside=null;
            if(target==null) focusGateThreat();
            else if(target.hp>0 && target.toGate()>0 && s.battle.enemies.contains(target)) {
                s.camera.focus(target.x,target.y-20);
                board.cameraChanged(); sync(true);
            }
            return;
        }
        s.savePrep();
        if(s.battle.startWave()) {
            scoutOpen=false; s.order=Order.NONE; s.notice=null; s.cues.play(Cues.MARCH);
            populate(); sync(true); board.resetClock();
            if(s.battle.wave==1) {
                Battle.Aid aid=s.battle.aid;
                s.hint(shortHints()?aid.title+" · 매 공세 1회\n"+aid.brief:
                        aid.title+"  ·  "+aid.brief+"  ·  공세당 한 번");
            } else if(s.battle.stageIndex==0 && s.battle.mode==Battle.Mode.CAMPAIGN && s.battle.wave==2) {
                s.hint("적을 누르면 집중 공격  ·  다시 누르면 해제");
            }
        }
    }
    private boolean shortHints() {
        return hintBand-message.getPaddingLeft()-message.getPaddingRight()
                <message.getPaint().measureText("장수의 이동 위치를 선택하세요.");
    }
    private void positionHint(String msg) {
        if(msg.isEmpty())return;
        int padding=message.getPaddingLeft()+message.getPaddingRight();
        boolean above=hintBand<s.dp(144);
        if(!above) {
            android.text.StaticLayout flow=android.text.StaticLayout.Builder
                    .obtain(msg,0,msg.length(),message.getPaint(),hintBand-padding)
                    .setIncludePad(false).setBreakStrategy(message.getBreakStrategy()).build();
            above=flow.getLineCount()>2;
        }
        message.setMaxWidth(above?s.dp(Math.min(406,s.widthDp()-24)):hintBand);
        message.setTranslationX(above?0:hintCenter);
        FrameLayout.LayoutParams p=(FrameLayout.LayoutParams)message.getLayoutParams();
        p.bottomMargin=s.dp(above?Math.max(55,orderHeight()+7):8)+(above?s.gestureBottom:0);
        message.setLayoutParams(p);
    }
    int previewTower() { return previewTower; }
    private void createScoutCard() {
        float scale=s.getResources().getConfiguration().fontScale;
        boolean tight=s.heightDp()<285 && scale>1.12f;
        scoutCard=s.stack(false); s.pad(scoutCard,8,tight?1:5,8,tight?2:6);
        scoutCard.setClickable(true); scoutCard.setElevation(s.dp(4));
        scoutCard.setBackground(s.panel(0xfa1b302e,0xffc5a06c,9));
        LinearLayout head=s.stack(true);
        scoutTitle=s.label("",s.compact()?13:15,GOLD,true); scoutTitle.setMaxLines(2); s.grow(head,scoutTitle,1);
        Button book=fieldButton("도감",Art.IRON,()->s.browseEnemy(inspecting));
        book.setTextSize(13);s.pad(book,1,0,1,0);
        book.setContentDescription("적 도감, 선택한 병종 상세 보기");
        head.addView(book,s.lp(50,48));s.gap(head,3);
        deploy=fieldButton("첫 배치",Art.JADE,s::openOpening);
        deploy.setTextSize(13);s.pad(deploy,1,0,1,0);
        deploy.setContentDescription("첫 배치, 진지 위치와 비용 미리 보기");
        head.addView(deploy,s.lp(76,48));s.gap(head,3);
        scoutClose=fieldButton("닫기",Art.IRON,this::clearCommand); scoutClose.setTextSize(13);s.pad(scoutClose,1,0,1,0);
        head.addView(scoutClose,s.lp(52,48)); scoutCard.addView(head,s.lp(FULL,48));
        scoutRows=s.stack(true); scoutCard.addView(scoutRows,s.lp(FULL,
                Math.max(48,Math.round((tight?39:43)*scale))));
        // Reserve the second line so switching tactics never moves the troop buttons.
        scoutHint=s.label("",13,WHITE,false); scoutHint.setLines(2);
        scoutHint.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        s.pad(scoutHint,3,tight?0:2,3,tight?0:1);
        scoutCard.addView(scoutHint,s.lp(FULL,WRAP));
        int preferred=scale>1.12f?492:450;
        FrameLayout.LayoutParams place=s.bounded(Math.min(preferred,s.widthDp()-12),WRAP,Gravity.BOTTOM|Gravity.END);
        place.rightMargin=s.dp(5); place.bottomMargin=buttonBottom+s.dp(tight?49:51);
        field.addView(scoutCard,place); scoutCard.setVisibility(View.GONE);
        scoutCard.addOnLayoutChangeListener((v,l,t,r,b,ol,ot,or,ob)->positionScoutCard());
    }
    private void positionScoutCard() {
        if(!scoutOpen || board==null || scoutCard==null || scoutCard.getHeight()==0) return;
        int bottom=scoutCard.getTop(),top=s.dp(54),height=scoutCard.getHeight();
        if(top>=bottom) { scoutCard.setTranslationY(0); return; }
        float above=0,below=0;
        for(Battle.Road lane:s.battle.stage.roads) {
          float[][] route=lane.path;
          for(int i=1;i<route.length;i++) {
            int x0=board.screenX(route[i-1][0]),y0=board.screenY(route[i-1][1]);
            int dx=board.screenX(route[i][0])-x0,dy=board.screenY(route[i][1])-y0;
            float length=(float)Math.hypot(dx,dy);
            int samples=Math.max(1,(int)Math.ceil(length/s.dp(14)));
            for(int j=0;j<samples;j++) {
                float t=(j+.5f)/samples,x=x0+dx*t,y=y0+dy*t;
                if(x<scoutCard.getLeft() || x>scoutCard.getRight()) continue;
                if(y>=top && y<=top+height) above+=length/samples;
                if(y>=bottom && y<=bottom+height) below+=length/samples;
            }
          }
        }
        scoutCard.setTranslationY(above<below ? top-bottom : 0);
    }
    private void requestAid() {
        Battle b=s.battle;
        if(s.sheet!=Sheet.NONE || s.asleep)return;
        boolean counter=b.counterWindow(b.boss());
        if(!b.callAid())return;
        s.cues.play(Cues.SUPPORT+b.aid.ordinal());
        if(s.order!=Order.NONE)clearCommand();
        String action=!counter?null:b.lord==Battle.Lord.WATER?"회복 차단":b.lord==Battle.Lord.BOAR?"돌진 저지":
                b.lord==Battle.Lord.TIGER?"질주 차단":"방패 집중 공격";
        if(counter)s.hint(b.aid.title+" · "+action);
        else s.hint(shortHints()?b.aid.title+" 발동\n"+b.aid.brief:b.aid.title+"  ·  "+b.aid.hint);
        board.invalidate();
    }
    private void showAid(Battle b,int state) {
        boolean battle=b.phase==Battle.Phase.WAVE;
        boolean counter=battle && state==COUNTER_WINDOW;
        scoutEntry.setBackground(plate(counter?Art.PAPER:battle && state==1?Art.JADE:Art.IRON));
        scoutEntry.setTextColor(counter?0xff382719:WHITE);
        if(counter) {
            String goal=b.lord==Battle.Lord.SUN?"속공":b.lord==Battle.Lord.WATER?"차단":"저지";
            scoutEntry.setText(b.aid.title+"\n"+goal);
            scoutEntry.setContentDescription(b.aid.title+" 지원, 지금 사용하면 "+goal+", "+b.lord.hint);
            inlineMark(scoutEntry,Art.SUPPORT[b.stageIndex],21);
            s.disabled(scoutEntry,true);
        } else if(battle) {
            scoutEntry.setText(state>=3?(state-2)+"초":state==2?"완료":b.aid.title);
            String status=state>=3?"발동 중":state==2?"사용 완료":state==0?"적 대기":"공세당 한 번";
            scoutEntry.setContentDescription(b.aid.title+" 지원, "+status+", "+b.aid.hint);
            inlineMark(scoutEntry,Art.SUPPORT[b.stageIndex],23);
            s.disabled(scoutEntry,state==1);
        } else {
            scoutEntry.setText(scoutOpen?"접기":"정찰");
            scoutEntry.setContentDescription(scoutOpen?"정찰 접기":(b.wave+1)+"차 공세 정찰");
            inlineMark(scoutEntry,Art.Mark.SCOUT,21);
            s.disabled(scoutEntry,true);
        }
    }
    // Put actionable advice in the free strip, never on top of a build site.
    private static final String[] BOSS_COUNTER={"투석대로 공략","돌풍으로 감속","뭉칠 때 봉화","반파 후 돌진"};
    private static final String[] LORD_COUNTER={"나팔로 방패 파괴","돌풍으로 저지","급류로 회복 차단","불비로 돌진 저지"};
    private static final int OPENING=-2;
    private void setBriefing(int next) {
        if(next==previewKind)return;
        previewKind=next;
        if(next==OPENING) {
            previewTitle="첫 배치  ›"; shortPreviewTitle="첫 배치  ›";previewCounter="추천 진지 보기";
            fullPreviewWidth=(int)Math.ceil(briefing.getPaint().measureText(previewCounter))+s.dp(59);
            shortPreviewWidth=(int)Math.ceil(briefing.getPaint().measureText(shortPreviewTitle))+s.dp(48);
            briefing.setBackground(plate(Art.JADE));
            briefing.setCompoundDrawablesRelative(s.art.mark(Art.Mark.GATE,s.dp(34)),null,null,null);
            briefing.setText(previewTitle+"\n"+previewCounter);
            briefing.setContentDescription("추천 첫 배치, 건설 위치와 군량 미리 보기");
            briefing.getLayoutParams().width=fullPreviewWidth;
        } else if(next>=0) {
            Battle b=s.battle;
            String unit=next==3?b.stage.bossName:enemyName(next)+" "+b.nextRoadKind(0,next)+"명";
            if(next==3 && b.mode.paired())unit=b.approach(b.nextBossRoad())+" · "+unit;
            String tactic=next==3 && (b.lord!=null || b.stageIndex!=0)?
                    (b.lord==null?BOSS_COUNTER:LORD_COUNTER)[b.stageIndex]:b.counter(next);
            previewTitle=unit+"  ›";
            shortPreviewTitle=next==3 && b.mode.paired()?b.approach(b.nextBossRoad())+" 대장 ›":previewTitle;
            previewCounter=tactic;
            int title=(int)Math.ceil(briefing.getPaint().measureText(previewTitle));
            fullPreviewWidth=Math.max(title,(int)Math.ceil(briefing.getPaint().measureText(tactic)))+s.dp(60);
            shortPreviewWidth=(int)Math.ceil(briefing.getPaint().measureText(shortPreviewTitle))+s.dp(49);
            briefing.setBackground(plate(next==3?Art.RED:Art.IRON));
            briefing.setCompoundDrawablesRelative(enemyBadge(b,next,s.dp(38)),null,null,null);
            briefing.setText(previewTitle+"\n"+tactic);
            briefing.setContentDescription(unit+", "+tactic+", 정찰 열기");
            briefing.getLayoutParams().width=fullPreviewWidth;
        }
        placeBriefing();
    }
    private void placeBriefing() {
        if(briefing==null)return;
        if(previewKind!=-1 && s.camera.atHome() && field.getWidth()>0) {
            int band=hintBand-s.dp(6);
            float center=field.getWidth()*.5f+hintCenter;
            int above=field.getHeight()-buttonBottom-s.dp(48+23);
            for(int mode=0;mode<2;mode++) {
                boolean full=mode==0;
                int w=full?fullPreviewWidth:shortPreviewWidth;
                if(w>band || full && 2*briefing.getLineHeight()>s.dp(46))continue;
                for(int attempt=0;attempt<3;attempt++) {
                    float move=attempt==0?0:(attempt==1?-1:1)*(band-w)*.5f;
                    float mid=center+move;
                    boolean free=true;
                    for(float[] p:s.battle.stage.pads)
                        if(board.screenY(p[1])>above && Math.abs(board.screenX(p[0])-mid)<w*.5f+s.dp(24)) {
                            free=false; break;
                        }
                    if(!free)continue;
                    if(briefing.getLayoutParams().width!=w) {
                        briefing.getLayoutParams().width=w;
                        briefing.setCompoundDrawablesRelative(previewKind==OPENING?s.art.mark(Art.Mark.GATE,s.dp(full?34:25)):
                                enemyBadge(s.battle,previewKind,s.dp(full?38:27)),null,null,null);
                        briefing.setText(full?previewTitle+"\n"+previewCounter:shortPreviewTitle);
                    }
                    briefing.setTranslationX(hintCenter+move);
                    briefing.setVisibility(View.VISIBLE);
                    return;
                }
            }
        }
        briefing.setVisibility(View.GONE);
    }
    void restoreScout(int kind) {
        if(board==null || s.battle.phase!=Battle.Phase.PREP)return;
        if(!scoutOpen)toggleScout();
        for(int i=0;i<scoutRows.getChildCount();i++) {
            Button button=(Button)scoutRows.getChildAt(i);
            if(Integer.valueOf(kind).equals(button.getTag())) {showTactics(button,kind,true);return;}
        }
    }
    private void toggleScout() {
        if(s.battle.phase!=Battle.Phase.PREP) return;
        if(scoutOpen) { clearCommand(); return; }
        scoutOpen=true; s.selectedPad=-1; s.order=Order.NONE; s.notice=null;
        // Bring the approach into view only when a zoomed or panned camera hides the entry.
        float[][] path=s.battle.stage.path;
        int entryX=board.screenX(path[0][0]),entryY=board.screenY(path[0][1]);
        boolean twin=s.battle.mode.paired();
        if(twin && !s.camera.atHome()) {
            s.camera.reset();
            board.cameraChanged();
        } else if(!s.camera.atHome() && (entryX<s.dp(8) || entryX>field.getWidth()-s.dp(8) ||
                entryY<s.dp(49) || entryY>field.getHeight()-s.dp(50))) {
            s.camera.focus(path[1][0],path[1][1]);
            board.cameraChanged();
        }
        int[] roster=s.battle.nextWaveRoster();
        scoutTitle.setText(twin?(s.battle.wave+1)+"차  ·  "+s.battle.approach(0)+" "+s.battle.nextRoadCount(0)+"명  /  "+s.battle.approach(1)+" "+s.battle.nextRoadCount(1)+"명":
                s.battle.stage.faction+" 정찰  ·  "+(s.battle.wave+1)+"차 공세");
        scoutRows.removeAllViews();
        int lanes=0;
        for(int number:roster)if(number>0)lanes++;
        int itemWidth=(scoutCard.getLayoutParams().width-s.dp(16)-(lanes-1)*s.dp(2))/lanes;
        int firstKind=roster[3]>0?3:roster[Battle.ADEPT]>0?Battle.ADEPT:roster[Battle.BEAST]>0?Battle.BEAST:
                roster[Battle.VANGUARD]>0?Battle.VANGUARD:
                roster[1]>=roster[2] && roster[1]>0?1:roster[2]>0?2:0;
        int encounter=s.battle.briefingKind();
        if(encounter>=0)firstKind=encounter;
        Button initial=null;
        for(int i=0;i<roster.length;i++) {
            if(roster[i]==0) continue;
            final int kind=i;
            Button item=new Button(s.host);
            item.setTag(kind);
            item.setStateListAnimator(null);item.setBackgroundTintList(null);
            item.setAllCaps(false);item.setIncludeFontPadding(false);
            item.setTextSize(13); item.setMaxLines(2);item.setMinWidth(0);item.setMinimumWidth(0);
            item.setGravity(Gravity.CENTER);
            android.graphics.drawable.StateListDrawable state=new android.graphics.drawable.StateListDrawable();
            state.addState(new int[]{android.R.attr.state_focused},s.panel(0xff19524e,0xffb4fbec,7));
            state.addState(new int[]{android.R.attr.state_pressed},s.panel(0xff2d544b,GOLD,7));
            state.addState(new int[]{android.R.attr.state_selected},s.panel(0xff473a27,GOLD,7));
            state.addState(new int[0],s.panel(0xff142927,0xff56736b,7));
            item.setBackground(state); s.pad(item,2,0,2,0);
            item.setText(enemyName(i)+"\n"+roster[i]+"명");
            int space=(int)(itemWidth-s.dp(6)-Math.max(item.getPaint().measureText(enemyName(i)),
                    item.getPaint().measureText(roster[i]+"명")));
            if(space>=s.dp(12)) {
                int side=Math.min(s.dp(28),space);
                item.setCompoundDrawablesRelative(enemyBadge(s.battle,kind,side),null,null,null);
            }
            item.setContentDescription((i==3?s.battle.stage.bossName:enemyName(i))+" "+roster[i]+"명, 대응법 보기");
            item.setOnClickListener(v->{s.cues.play(Cues.TAP);showTactics(item,kind,true);});
            if(i==firstKind)initial=item;
            LinearLayout.LayoutParams cell=new LinearLayout.LayoutParams(0,FULL,1);
            if(scoutRows.getChildCount()>0)cell.setMarginStart(s.dp(2));
            scoutRows.addView(item,cell);
        }
        showTactics(initial,firstKind,firstKind==3 && twin);
        populate(); sync(true);
        if(!scoutClose.isInTouchMode()) scoutClose.requestFocus();
    }
    private void showTactics(Button selected,int kind,boolean inspect) {
        inspecting=kind;
        Battle b=s.battle;
        scoutRoutes=(1<<b.stage.roads.length)-1;
        if(inspect && b.mode.paired()) {
            int a=b.nextRoadKind(0,kind),z=b.nextRoadKind(1,kind);
            scoutRoutes=(a>0?1:0)|(z>0?2:0);
            scoutTitle.setText(enemyName(kind)+"  ·  "+b.approach(0)+" "+a+"명  /  "+b.approach(1)+" "+z+"명");
            board.invalidate();
        }
        for(int i=0;i<scoutRows.getChildCount();i++) {
            Button item=(Button)scoutRows.getChildAt(i);
            boolean active=item==selected;
            item.setSelected(active); item.setTextColor(active?GOLD:WHITE);
        }
        String tip;
        if(kind==3) {
            int lane=s.battle.nextBossRoad();
            String path=s.battle.mode.paired()?s.battle.approach(lane)+" · ":"";
            String[] notes={"화살 저항  ·  "+b.counter(kind),"주기적으로 질주합니다. 감속이 유리합니다.",
                    "주위 적을 재촉합니다. 봉화로 막으세요.","반파되면 돌진합니다. 예비 화력을 남기세요."};
            tip=path+b.stage.bossName+"\n"+(b.lord!=null?b.lord.hint:notes[s.chapter]);
        } else tip=b.scoutTip(kind);
        scoutHint.setCompoundDrawablePadding(s.dp(6));
        scoutHint.setCompoundDrawablesRelative(enemyBadge(b,kind,s.dp(s.compact()?32:36)),null,null,null);
        scoutHint.setText(tip);
    }
    private int rightInset() { return Math.max(0,s.gestureRight-s.dp(20)); }
    private void corner(View v,int w,int h,int gravity) {
        FrameLayout.LayoutParams lp=s.bounded(w,h,gravity);
        int edge=s.dp(5);
        int extra=(gravity&Gravity.RELATIVE_HORIZONTAL_GRAVITY_MASK)==Gravity.END?rightInset():0;
        lp.setMargins(edge,edge,edge+extra,edge); field.addView(v,lp);
    }
    private void positionSiteMenu() {
        if(field==null || siteMenu==null || board==null || s.selectedPad<0 || siteMenu.getWidth()==0) return;
        float[] site=s.battle.stage.pads[s.selectedPad];
        int x=board.screenX(site[0]), y=board.screenY(site[1]);
        int w=siteMenu.getWidth(),h=siteMenu.getHeight(),edge=s.dp(5);
        int top=s.dp(55),bottom=Math.max(edge,field.getHeight()-h-edge);
        int right=Math.max(edge,field.getWidth()-w-edge);
        Battle.Tower tower=s.battle.towers[s.selectedPad];
        float range=tower!=null?Battle.range(tower.type,Math.min(Battle.MAX_LEVEL,tower.level+1)):
                comparing?Battle.range(previewTower,1):0;
        int outer=Math.round(range*s.camera.scale())+edge;
        // Allow for the tallest upgrade badge above the selected roof, including the rotating corners.
        int roof=range>0?Math.round((tower!=null?94:69)*s.camera.scale()):s.dp(18);
        // Score alternatives when the player opens the panel. Never chase moving enemies under a finger.
        float best=Float.POSITIVE_INFINITY;
        int chosenLeft=edge,chosenTop=bottom;
        int variants=range>0?7:5;
        for(int a=0;a<variants;a++) {
            int cx=a==0?x-w/2:a==1?edge:a==2?right:a==3?x-w-s.dp(34):
                    a==4?x+s.dp(34):a==5?x-w-outer:x+outer;
            int left=Math.max(edge,Math.min(right,cx));
            for(int j=0;j<variants;j++) {
                int cy=j==0?y-roof-h:j==1?y+s.dp(16):j==2?bottom:j==3?top:j==4?y-h/2:
                        j==5?y-outer-h:y+outer;
                int upper=Math.min(bottom,Math.max(top,cy));
                if(gateThreat!=null && left+w>field.getWidth()-s.dp(116))
                    upper=Math.max(edge,Math.min(upper,bottom-s.dp(51)));
                float loss=coverCost(left,upper,w,h,x,y,roof,range);
                if(loss<best) { best=loss; chosenLeft=left; chosenTop=upper; }
            }
        }
        // A busy short screen can leave only a thin free strip between two rows of plots.
        // The edges of a maximal free rectangle always touch a plot or the screen edge.
        if(comparing && best>=PLOT_BLOCKED && s.camera.atHome()) {
            float[][] plots=s.battle.stage.pads;
            for(int gap=15;gap>0 && best>=PLOT_BLOCKED;gap-=7) {
                int inset=s.dp(gap);
                int limit=plots.length*2+2;
                for(int i=0;i<limit;i++) {
                    int left=i<2?(i==0?edge:right):board.screenX(plots[i/2-1][0])+((i&1)==0?inset:-inset-w);
                    if(left<edge || left>right)continue;
                    for(int j=0;j<limit;j++) {
                        int upper=j<2?(j==0?top:bottom):board.screenY(plots[j/2-1][1])+((j&1)==0?inset:-inset-h);
                        if(upper<top || upper>bottom)continue;
                        if(gateThreat!=null && left+w>field.getWidth()-s.dp(116) && upper>bottom-s.dp(51))continue;
                        int clearance=plotClearance(left,upper,w,h);
                        if(clearance<inset)continue;
                        float loss=coverCost(left,upper,w,h,x,y,roof,range);
                        if(loss<best) { best=loss; chosenLeft=left; chosenTop=upper; }
                    }
                }
            }
        }
        siteMenu.setTranslationX(chosenLeft);
        siteMenu.setTranslationY(chosenTop);
    }
    private static final int PLOT_BLOCKED=1000;
    private int plotClearance(int left,int top,int w,int h) {
        int gap=Integer.MAX_VALUE;
        for(float[] p:s.battle.stage.pads) {
            int x=board.screenX(p[0]),y=board.screenY(p[1]);
            int clearance=Math.max(Math.max(left-x,x-left-w),Math.max(top-y,y-top-h));
            gap=Math.min(clearance,gap);
        }
        return gap;
    }
    private float coverCost(int l,int t,int w,int h,int x,int y,int roof,float range) {
        int r=l+w,b=t+h,k=s.dp(15);
        float d=(float)Math.hypot(Math.max(0,Math.abs(x-l-w/2)-w/2),Math.max(0,Math.abs(y-t-h/2)-h/2));
        boolean fight=s.battle.phase==Battle.Phase.WAVE;
        float score=d/k*(fight?.55f:1.5f)+.065f*Math.abs(l+w/2-x)/k;
        if(comparing) {
            int clearance=plotClearance(l,t,w,h);
            if(clearance<k)score+=PLOT_BLOCKED*(1+(k-clearance)/(float)k);
        }
        if(x>=l-2*k && x<=r+2*k && y+k>t && y-roof<b)score+=500;
        if(bossBanner.isShown() && t<bossBanner.getY()+bossBanner.getHeight() &&
                l<bossBanner.getX()+bossBanner.getWidth() && r>bossBanner.getX())score+=180;
        for(int i=0;i<s.battle.enemies.size();i++) {
            Battle.Enemy e=s.battle.enemies.get(i);
            int ex=board.screenX(e.x),ey=board.screenY(e.y-19);
            if(ex>=l-k && ex<=r+k && ey>=t-k && ey<=b+k)score+=e.kind==3 || e==gateThreat?180:22;
        }
        if(!comparing)for(int i=0;i<s.battle.towers.length;i++) {
            if(i==s.selectedPad)continue;
            float[] a=s.battle.stage.pads[i];
            int px=board.screenX(a[0]),py=board.screenY(a[1]);
            if(px>=l-k && px<=r+k && py>=t-k && py<=b+k)
                score+=s.battle.towers[i]==null?3:4;
        }
        int hx=board.screenX(s.battle.hero.x),hy=board.screenY(s.battle.hero.y-18);
        if(hx>=l-k && hx<=r+k && hy>=t-k && hy<=b+k)score+=fight?28:5;
        if(s.battle.ally!=null) {
            int ax=board.screenX(s.battle.ally.x),ay=board.screenY(s.battle.ally.y-18);
            if(ax>=l-k && ax<=r+k && ay>=t-k && ay<=b+k)score+=fight?28:5;
        }
        // Sample long straights too. Checking only the ends misses the road right below a tower.
        float[] plot=s.battle.stage.pads[s.selectedPad];
        for(Battle.Road lane:s.battle.stage.roads) {
            for(int i=1;i<lane.path.length;i++) {
                float[] from=lane.path[i-1],to=lane.path[i];
                float length=lane.ends[i]-lane.ends[i-1];
                int samples=1+(int)(length/16);
                for(int n=0;n<samples;n++) {
                    float at=(n+.5f)/samples;
                    float wx=from[0]+(to[0]-from[0])*at,wy=from[1]+(to[1]-from[1])*at;
                    int px=board.screenX(wx),py=board.screenY(wy);
                    if(px<l || px>r || py<t-k/2 || py>b+k/2)continue;
                    float dx=plot[0]-wx,dy=plot[1]-wy;
                    score+=length/samples*(dx*dx+dy*dy<=range*range?.19f:fight?.036f:.011f);
                }
            }
        }
        return score;
    }
    private TextView stat(LinearLayout bar,Art.Mark mark,int ink) {
        TextView t=s.label("",s.compact()?13:15,ink,true);
        t.setGravity(Gravity.CENTER_VERTICAL);
        t.setCompoundDrawablePadding(s.dp(3));
        t.setCompoundDrawablesRelative(s.art.mark(mark,s.dp(s.compact()?18:21)),null,null,null);
        s.single(t); bar.addView(t,s.lp(WRAP,FULL)); return t;
    }
    private Drawable plate(int type) {
        int vertical=s.dp(s.getResources().getConfiguration().fontScale>1.12f?1:4);
        return new InsetDrawable(s.art.fieldPlate(type),s.dp(2),vertical,s.dp(2),vertical);
    }
    private void setSymbol(Button b,Art.Mark mark) {
        b.setText("");
        b.setForegroundGravity(Gravity.CENTER);
        b.setForeground(s.art.mark(mark,s.dp(25)));
    }
    private void inlineMark(Button button,Art.Mark mark,int desired) {
        float text=0;
        for(String line:button.getText().toString().split("\\n"))
            text=Math.max(text,button.getPaint().measureText(line));
        int room=button.getLayoutParams().width-s.dp(19)-(int)Math.ceil(text);
        Drawable icon=mark==null || room<s.dp(14)?null:s.art.mark(mark,Math.min(s.dp(desired),room));
        int inset=icon==null?s.dp(4):Math.max(s.dp(7),
                (button.getLayoutParams().width-icon.getBounds().width()-s.dp(4)-(int)Math.ceil(text))/2-1);
        button.setPadding(inset,0,inset,0);
        button.setCompoundDrawablePadding(s.dp(2));
        button.setCompoundDrawablesRelative(icon,null,null,null);
    }
    private Button fieldButton(String text,int type,Runnable run) {
        Button b=s.button(text,type,run);
        if(s.getResources().getConfiguration().fontScale>1.12f)b.setLineSpacing(0,.89f);
        b.setBackground(plate(type));
        return b;
    }
    private int orderCount() { return s.battle.ally==null && s.battle.wagon==null?3:4; }
    void frameField(int width,int height) {
        int row=orderCount()*(s.dp(orderWidth())+s.dp(2))+s.dp(7);
        int above=height-s.dp(orderHeight())-orderMargin();
        s.camera.layoutField(width,height,s.dp(10),s.battle.stage,row,above,entryWidth,
                height-s.dp(48)-buttonBottom,s.dp(s.widthDp()>760?255:198));
    }
    private int orderWidth() {
        boolean narrow=s.widthDp()<490;
        int base=narrow?48:s.compact()?52:64;
        return Math.min(base+Math.max(0,Math.round((s.getResources().getConfiguration().fontScale-1)*16)),
                Math.max(48,(s.widthDp()-182)/orderCount()));
    }
    private int orderMargin() {
        // On a short field keep the touch centre above the mandatory gesture strip.
        return s.compact()?Math.max(s.dp(5),s.gestureBottom-s.dp(17)):Math.max(s.dp(5),s.gestureBottom+s.dp(1));
    }
    private int orderHeight() {
        return Math.round((s.compact()?52:67)+Math.max(0,s.getResources().getConfiguration().fontScale-1)*10);
    }
    private void add(int slot,String text,int art,Runnable run) {
        Button b=fieldButton(text,art,run); b.setTextSize(s.compact()?13:14);
        choices[slot]=b;
        if(s.selectedPad>=0) {
            if(commands.getChildCount()>0) s.gap(commands,2);
            s.pad(b,4,0,4,0);
            boolean building=!comparing && s.battle.towers[s.selectedPad]==null;
            int count=building?Battle.QUICK_COUNT:3;
            int width=slot==CLOSE || slot==EDIT?51:Math.min(
                    (comparing?85:s.compact()?101:113)+Math.round(34*Math.max(0,s.getResources().getConfiguration().fontScale-1)),
                    Math.max(48,(s.widthDp()-(building?143:84))/count));
            if(narrowPreview)width=slot==0?59:51;
            commands.addView(b,s.lp(width,FULL));
        } else {
            if(leftOrders.getChildCount()>0)s.gap(leftOrders,2);
            leftOrders.addView(b,s.lp(orderWidth(),FULL));
        }
    }
    private void orderFace(Button b,String label,String description,int token,boolean selected) {
        b.setText(label); b.setContentDescription(description);
        b.setSelected(selected); b.setSingleLine(true); b.setTextSize(13);
        b.setTextColor(selected?0xffffeeac:WHITE);
        b.setGravity(Gravity.CENTER_HORIZONTAL|Gravity.BOTTOM);
        b.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        s.pad(b,1,0,1,2);
        OrderMedallion badge=new OrderMedallion(s,token,b.getLineHeight()+s.dp(4),b==choices[2]);
        b.setBackground(badge);
        if(b==choices[1])signalReady=badge;
        if(b==choices[0])heroReady=badge;
        if(b==choices[2])allyReady=badge;
        if(token==OrderMedallion.ESCORT || b==choices[3] && s.order==Order.CAMP)return;
        b.setOnTouchListener(new OrderDrag(b==choices[0]?Order.HERO:b==choices[2]?Order.ALLY:
                b==choices[1]?Order.SIGNAL:Order.GUARD));
    }
    private void officerButton(Battle.Hero player,boolean ally) {
        int slot=ally?2:0;
        Order command=ally?Order.ALLY:Order.HERO;
        String label=ally?"부장":s.battle.ally==null?"장수":"주장";
        boolean active=s.order==command;
        add(slot,label,active?Art.PAPER:Art.JADE,()->setOrder(s.order==command?Order.NONE:command));
        orderFace(choices[slot],active?"취소":label,active?label+" 이동 취소":
                label+" 이동, "+Battle.HERO_NAMES[player.type],player.type/2*4+player.type%2,active);
    }
    /** Keep the native tap action. Only arm a drag after leaving the thumb strip. */
    private final class OrderDrag implements View.OnTouchListener {
        private final Order command;
        private final int slop=ViewConfiguration.get(s.host).getScaledTouchSlop();
        private final Rect origin=new Rect();
        private final WarBoard owner=board;
        private float startX,startY;
        private boolean dragging,aborted,choosing;
        OrderDrag(Order order) { command=order; }
        @Override public boolean onTouch(View view,MotionEvent event) {
            int eventType=event.getActionMasked();
            if(owner!=board || s.sheet!=Sheet.NONE || s.asleep || s.battle==null) return true;
            if(eventType==MotionEvent.ACTION_DOWN)
                choosing=command==Order.SIGNAL && s.battle.phase==Battle.Phase.PREP;
            if(choosing)return false;
            if((command==Order.SIGNAL || command==Order.GUARD) && s.battle.phase!=Battle.Phase.WAVE) {
                aborted=true; view.setPressed(false); return true;
            }
            if(eventType==MotionEvent.ACTION_DOWN) {
                s.camera.release();
                // Use one local coordinate space even inside a rotated tablet window.
                // The single-line text can scroll inside an otherwise stationary button.
                view.getDrawingRect(origin);
                field.offsetDescendantRectToMyCoords(view,origin);
                origin.offset(-owner.getLeft(),-owner.getTop());
                startX=event.getX(); startY=event.getY();
                aborted=dragging=false; view.setPressed(true);
                return true;
            }
            if(eventType==MotionEvent.ACTION_POINTER_DOWN || eventType==MotionEvent.ACTION_CANCEL) {
                view.setPressed(false); aborted=true;
                if(dragging) { dragging=false; owner.endDrop(); clearCommand(); }
                return true;
            }
            if(aborted) return true;
            float x=event.getX()+origin.left,y=event.getY()+origin.top;
            boolean moved=Math.hypot(event.getX()-startX,event.getY()-startY)>slop;
            if(eventType==MotionEvent.ACTION_MOVE && !dragging && moved && !overControls(x,y)) {
                dragging=true;
                s.order=command; s.notice=null; signalCount=-1;
                setBriefing(-1);
                focusButton.setVisibility(View.GONE);
                view.setPressed(true); s.cues.play(Cues.TAP);
            }
            if(dragging && eventType==MotionEvent.ACTION_MOVE) {
                owner.previewDrop(x,y);
            } else if(eventType==MotionEvent.ACTION_UP) {
                view.setPressed(false);
                if(!dragging) {
                    if(!moved) view.performClick();
                    return true;
                }
                dragging=false;
                boolean valid=owner.previewDrop(x,y) && s.order==command;
                owner.endDrop();
                if(!valid) { clearCommand(); return true; }
                float wx=s.camera.worldX(x),wy=s.camera.worldY(y);
                if(command==Order.SIGNAL && s.battle.signalTargets(wx,wy)==0) {
                    clearCommand(); s.hint("범위 안에 적이 없어 취소했습니다."); return true;
                }
                point(wx,wy,-1);
            }
            return true;
        }
    }
    /** Reserve the entire caption line for the Korean name. The cost stays next to the
     * matching field illustration even when the player uses enlarged system text. */
    private void buildFace(Button b,int type,boolean affordable) {
        int width=b.getLayoutParams().width-s.dp(15);
        String name=Battle.TOWER_NAMES[type],amount=Integer.toString(Battle.BUILD_COST[type]);
        Paint price=new Paint(b.getPaint());
        price.setColor(affordable?GOLD:0xffffa488);
        price.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        price.setTextAlign(Paint.Align.LEFT);
        int text=(int)Math.ceil(price.measureText(amount));
        int height=commands.getLayoutParams().height-b.getLineHeight()-s.dp(12);
        int gap=s.dp(3),store=s.dp(15);
        int side=Math.min(Math.max(s.dp(18),height),width-text-gap);
        boolean showMark=side+gap*2+store+text<=width;
        int priceX=side+gap+(showMark?store+gap:0);
        Drawable grain=showMark?s.art.mark(Art.Mark.STORES,store):null;
        Drawable offer=new Drawable() {
            final RectF box=new RectF();
            @Override public void draw(Canvas c) {
                box.set(0,0,side,side);
                s.painter.drawPiece(c,WarPainter.towerPiece(type,1),box);
                float mid=side*.53f;
                if(grain!=null) {
                    int left=side+gap,top=Math.round(mid-store*.5f);
                    grain.setBounds(left,top,left+store,top+store);
                    grain.draw(c);
                }
                c.drawText(amount,priceX,mid-(price.ascent()+price.descent())*.5f,price);
            }
            @Override public void setAlpha(int value) {price.setAlpha(value);}
            @Override public void setColorFilter(ColorFilter value) {price.setColorFilter(value);}
            @Override public int getOpacity() {return PixelFormat.TRANSLUCENT;}
        };
        offer.setBounds(0,0,priceX+text,side);
        b.setMaxLines(1); b.setGravity(Gravity.CENTER);
        b.setBackground(plate(affordable?Art.JADE:Art.IRON));
        b.setPaddingRelative(s.dp(3),0,s.dp(3),0);
        b.setCompoundDrawablePadding(0);
        b.setCompoundDrawables(null,offer,null,null);
        b.setText(name.length()==4 && b.getPaint().measureText(name)>width+ s.dp(5)?"쇠사슬":name);
        b.setAlpha(affordable?1f:.88f);
    }
    private android.graphics.drawable.Drawable illustration(int piece,int dpSize) {
        int side=s.dp(dpSize);
        android.graphics.drawable.Drawable badge=new android.graphics.drawable.Drawable() {
            final android.graphics.RectF frame=new android.graphics.RectF();
            @Override public void draw(android.graphics.Canvas c) {
                frame.set(getBounds()); s.painter.drawPiece(c,piece,frame);
            }
            @Override public void setAlpha(int value) {}
            @Override public void setColorFilter(android.graphics.ColorFilter value) {}
            @Override public int getOpacity() {return android.graphics.PixelFormat.TRANSLUCENT;}
        };
        badge.setBounds(0,0,side,side);
        return badge;
    }
    private void populate() {
        board.endDrop();
        if(s.selectedPad<0 || s.battle.towers[s.selectedPad]!=null)comparing=false;
        // Removing a pressed order can synchronously send ACTION_CANCEL. Its old listener
        // must not clear the command again while we are replacing the same strip.
        for(int i=0;i<leftOrders.getChildCount();i++) leftOrders.getChildAt(i).setOnTouchListener(null);
        commands.removeAllViews(); leftOrders.removeAllViews(); signalReady=heroReady=allyReady=null;
        java.util.Arrays.fill(choices,null);
        boolean editing=s.selectedPad>=0;
        siteMenu.setVisibility(editing?View.VISIBLE:View.GONE);
        scoutCard.setVisibility(scoutOpen?View.VISIBLE:View.GONE);
        deploy.setVisibility(s.battle.emptyOpening()?View.VISIBLE:View.GONE);
        leftOrders.setVisibility(editing || scoutOpen?View.GONE:View.VISIBLE);
        if(s.selectedPad>=0) {
            int pad=s.selectedPad; Battle.Tower tower=s.battle.towers[pad];
            // Dock the range beside the buttons when a second row would cover another plot.
            narrowPreview=comparing && (s.heightDp()<345 || s.widthDp()<590);
            siteMenu.setOrientation(narrowPreview?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
            int rim=narrowPreview?2:5,edge=narrowPreview?1:3;
            s.pad(siteMenu,rim,edge,rim,edge);
            s.pad(siteName,narrowPreview?1:5,0,narrowPreview?1:3,0);
            siteName.setGravity(narrowPreview?Gravity.CENTER:Gravity.CENTER_VERTICAL|Gravity.START);
            siteName.setLineSpacing(0,narrowPreview?.87f:1f);
            siteName.setLayoutParams(narrowPreview?s.lp(86,48):s.lp(FULL,WRAP));
            siteName.setContentDescription(null);
            siteName.setText(siteTitle(pad,tower));
            commands.getLayoutParams().width=narrowPreview?WRAP:FULL;
            commands.getLayoutParams().height=s.dp(comparing?48:tower==null?(s.compact()?61:69):(s.compact()?57:62));
            if(comparing) {
                final int kind=previewTower;
                add(0,"건설",Art.JADE,()->construct(pad,kind));
                add(1,narrowPreview?"변경":"다른 진지",Art.IRON,()->{ comparing=false; previewTower=-1; populate(); sync(true); });
                if(narrowPreview) {
                    choices[1].setContentDescription("다른 진지 선택");
                    siteName.setContentDescription((pad+1)+"번 터, "+Battle.TOWER_NAMES[kind]+" "+
                            (kind==Battle.CAMP?"배치 거리 ":"사거리 ")+(int)Battle.range(kind,1)+
                            (warnsAboutGuardian(pad)?", 공세에 쓰면 문장 도전 종료":""));
                }
            } else if(tower==null) {
                for(int slot=0;slot<Battle.QUICK_COUNT;slot++) {
                    final int n=s.lineup.get(slot);
                    add(n,Battle.TOWER_NAMES[n],Art.JADE,()->construct(pad,n));
                    choices[n].setOnFocusChangeListener((v,focused)->{ if(focused) showRange(n); });
                    choices[n].setOnLongClickListener(v->{ compareSites(pad,n); return true; });
                }
                add(EDIT,"편성",Art.RED,s::openLineup);
                choices[EDIT].setContentDescription("진지 편성, 시연과 빠른 건설 변경");
            } else {
                int cost=s.battle.upgradeCost(pad);
                boolean large=s.widthDp()>=500 && s.getResources().getConfiguration().fontScale<=1.1f;
                add(0,cost<0?"전환\n"+tower.nextTactic():"강화  "+cost,Art.JADE,()->{
                    if(cost<0 && s.battle.switchTactic(pad)) {
                        s.cues.play(Cues.SWITCH);
                        s.savePrep(); confirmSell=false; populate(); sync(true);
                        choices[0].announceForAccessibility(tower.tactic()+" 전환 완료");
                    } else if(cost>=0 && s.battle.upgrade(pad)) {
                        s.cues.play(tower.level==Battle.MAX_LEVEL?Cues.CROWN:Cues.RAISE);
                        s.savePrep(); confirmSell=false; populate(); sync(true);
                        s.hint(Battle.TOWER_NAMES[tower.type]+"  "+tower.level+"단계");
                    }
                });
                if(large) {
                    Drawable icon=cost<0?illustration(tower.alternate?WarPainter.towerPiece(tower.type,tower.level):
                            WarPainter.alternatePiece(tower.type),28):tower.type>=Battle.THUNDER?
                            illustration(WarPainter.towerPiece(tower.type,tower.level+1),28):
                            s.art.command(tower.level==1?4:tower.type,s.dp(24));
                    choices[0].setCompoundDrawablesRelative(icon,null,null,null);
                }
                boolean free=s.battle.canRearrange();
                add(1,(free?"회수  +":confirmSell?"철거 확인  +":"철거  +")+s.battle.sellValue(pad),
                        confirmSell?Art.RED:Art.IRON,()->{
                    if(!s.battle.canRearrange() && !confirmSell) { confirmSell=true; populate(); sync(true); return; }
                    if(s.battle.sell(pad)) {
                        s.savePrep();
                        if(free) { populate(); sync(true); }
                        else { clearCommand(); s.hint("진지를 철거하고 군량의 70%를 회수했습니다."); }
                    }
                });
                if(free)choices[1].setContentDescription("회수, 군량 "+s.battle.sellValue(pad)+" 전액 돌려받기");
                if(large && !confirmSell)choices[1].setCompoundDrawablesRelative(s.art.command(5,s.dp(23)),null,null,null);
                if(tower.type==Battle.CAMP) {
                    add(2,"집결지\n이동",Art.JADE,()->{
                        s.rallyPad=pad; setOrder(Order.CAMP);
                    });
                    choices[2].setContentDescription("집결지 이동");
                    if(s.widthDp()>=515)choices[2].setCompoundDrawablesRelative(s.art.badge(Art.FLAG,s.dp(24)),null,null,null);
                } else {
                    add(2,tower.eliteFirst?"표적\n정예 우선":"표적\n선두 우선",Art.IRON,()->{
                        if(!s.battle.togglePriority(pad)) return;
                        s.savePrep(); confirmSell=false; populate(); sync(true);
                    });
                    choices[2].setContentDescription("표적 "+(tower.eliteFirst?"정예 우선":"선두 우선")+", 누르면 전환");
                }
            }
            add(CLOSE,"닫기",Art.IRON,this::clearCommand);
            positionSiteMenu();
            siteMenu.post(this::positionSiteMenu);
            if(!siteMenu.isInTouchMode()) {
                siteMenu.post(()->{
                    if(siteMenu==null || !siteMenu.isShown()) return;
                    for(Button b:choices) if(b!=null && b.isEnabled()) { b.requestFocus(); break; }
                });
            }
        } else {
            officerButton(s.battle.hero,false);
            if(s.battle.ally!=null)officerButton(s.battle.ally,true);
            Battle.Signal spell=s.battle.signal();
            add(1,spell.name,s.order==Order.SIGNAL?Art.PAPER:Art.JADE,()->{
                if(s.asleep || s.sheet!=Sheet.NONE || s.battle==null)return;
                if(s.battle.phase==Battle.Phase.PREP && s.guardianCount()>0) {
                    s.order=Order.NONE; s.notice=null; s.sheet=Sheet.SIGNALS; s.rebuild();
                } else if(s.battle.phase==Battle.Phase.WAVE && s.battle.skillCooldown<=0)
                    setOrder(s.order==Order.SIGNAL?Order.NONE:Order.SIGNAL);
            });
            orderFace(choices[1],spell.name,spell.name+" 지원",
                    spell==Battle.Signal.BEACON?2:OrderMedallion.GUARDIAN+spell.guardian(),s.order==Order.SIGNAL);
            boolean cancel=s.order==Order.GUARD || s.order==Order.CAMP;
            add(3,"창병",cancel?Art.PAPER:Art.JADE,()->setOrder(cancel?Order.NONE:Order.GUARD));
            orderFace(choices[3],cancel?"취소":"창병",cancel?"집결 취소":"창병 집결",3,cancel);
            if(s.battle.wagon!=null) {
                add(4,"호위",Art.JADE,this::escort);
                orderFace(choices[4],"호위","수레 호위 시작",OrderMedallion.ESCORT,s.battle.wagon.following);
            }
        }
    }
    private void escort() {
        if(s.battle.toggleEscort()) {
            s.camera.release();
            boolean tracking=s.camera.followCart(s.battle.wagon);
            if(tracking)board.cameraChanged();
            s.savePrep(); clearCommand();
            s.hint(tracking?"수레 추적 중  ·  전장을 끌면 해제":
                    s.battle.wagon.following?"수레 호위 중  ·  확대하면 수레 추적":"호위를 해제했습니다.");
        }
    }
    boolean tapWagon(float x,float y,float other) {
        Battle.Wagon w=s.battle.wagon;
        if(w==null || w.arrived || s.order!=Order.NONE || s.selectedPad>=0 || scoutOpen ||
                s.sheet!=Sheet.NONE || s.asleep)return false;
        float dx=x-w.x,dy=y-w.y+20;
        if(dx*dx+dy*dy>=Math.min(29*29,other))return false;
        escort(); return true;
    }
    private void construct(int pad,int kind) {
        if(pad!=s.selectedPad || s.sheet!=Sheet.NONE || s.asleep)return;
        if(s.battle.build(pad,kind)) {
            s.cues.play(Cues.BUILD); s.savePrep(); clearCommand();
            s.hint(Battle.TOWER_NAMES[kind]+" 건설  ·  "+Battle.TOWER_HINTS[kind]);
        } else if(!comparing)showRange(kind);
    }
    private void compareSites(int pad,int kind) {
        if(pad!=s.selectedPad || s.sheet!=Sheet.NONE || s.asleep || s.battle.towers[pad]!=null)return;
        comparing=true; previewTower=kind;
        populate(); sync(true);
    }
    private boolean warnsAboutGuardian(int pad) {
        Battle f=s.battle;
        return f.canEarnGuardian() && s.stars(f.stageIndex)>0 && !s.guardian(f.stageIndex) &&
                f.newPost(pad) && f.postCount()>=Battle.GUARDIAN_LIMIT;
    }
    private String siteTitle(int pad,Battle.Tower tower) {
        Battle f=s.battle;
        boolean warn=tower==null && warnsAboutGuardian(pad);
        if(tower==null && previewTower>=0) {
            if(narrowPreview)return warn?"터 초과\n도전 종료":Battle.TOWER_NAMES[previewTower]+"\n"+
                    (previewTower==Battle.CAMP?"배치 ":"사거리 ")+(int)Battle.range(previewTower,1);
            int missing=Battle.BUILD_COST[previewTower]-f.gold;
            String detail=missing>0?"군량 "+missing+" 부족":Battle.TOWER_HINTS[previewTower];
            return (pad+1)+"번 터  ·  "+Battle.TOWER_NAMES[previewTower]+
                    (previewTower==Battle.CAMP?"  ·  배치 거리 ":"  ·  사거리 ")+(int)Battle.range(previewTower,1)+
                    (warn?"\n공세에 쓰면 "+Battle.GUARDIANS[f.stageIndex]+" 도전 종료":comparing?"":"  ·  "+detail);
        }
        if(tower==null) {
            if(warn)
                return (pad+1)+"번 터  ·  공세에 쓰면 "+Battle.GUARDIANS[f.stageIndex]+" 도전 종료";
            return (pad+1)+"번 터  ·  길게 눌러 사거리 확인";
        }
        int level=tower.level,type=tower.type;
        String name=(pad+1)+"번 터  ·  "+Battle.TOWER_NAMES[type]+" "+level+"단계";
        String target=s.battle.focused()!=null && s.battle.priorityTarget(tower)==s.battle.focused()?"  ·  집중 공격":
                s.battle.phase!=Battle.Phase.WAVE?"":targetKind<0?"  ·  사거리 안 적 없음":
                "  ·  조준 "+(targetKind==3?s.battle.stage.bossName:enemyName(targetKind));
        if(level==Battle.MAX_LEVEL) {
            String aiming=type==Battle.CAMP?"":targetKind<0?"":target;
            return (pad+1)+"번 "+Battle.TOWER_NAMES[type]+" 3단계  ·  "+tower.tactic()+aiming+
                    "\n공격력 "+Math.round(tower.power())+(type==Battle.CAMP?"   배치 ":"   사거리 ")+
                    (int)Battle.range(type,level)+"  ·  "+tower.summary();
        }
        if(type==Battle.CAMP) {
            String soldiers="창병 "+tower.detachment()+"명";
            if(level<Battle.MAX_LEVEL)soldiers+=" → "+(level+1)+"명";
            String strength="공격력 "+Math.round(Battle.attackPower(type,level));
            if(level<Battle.MAX_LEVEL)strength+=" → "+Math.round(Battle.attackPower(type,level+1));
            return name+"  ·  "+soldiers+"\n"+strength+"    배치 거리 "+(int)Battle.range(type,level);
        }
        if(type==Battle.THUNDER) {
            String limit="번개 "+(level+1)+"명 → "+(level+2)+"명";
            return name+"  ·  "+limit+target+"\n공격력 "+Math.round(tower.power())+" → "+
                    Math.round(Battle.attackPower(type,level+1))+"   사거리 "+(int)Battle.range(type,level)+
                    " → "+(int)Battle.range(type,level+1);
        }
        String power="공격력 "+Math.round(Battle.attackPower(type,level));
        String range="사거리 "+(int)Battle.range(type,level);
        return name+" → "+(level+1)+"단계"+target+"\n"+power+" → "+Math.round(Battle.attackPower(type,level+1))+
                "   "+range+" → "+(int)Battle.range(type,level+1);
    }
    private void showRange(int kind) {
        if(s.selectedPad<0 || s.battle.towers[s.selectedPad]!=null) return;
        if(previewTower>=0 && previewTower!=kind)markPreview(previewTower,false);
        previewTower=kind;
        markPreview(kind,true);
        siteName.setText(siteTitle(s.selectedPad,null));
        board.invalidate();
    }
    private void markPreview(int kind,boolean active) {
        Button b=choices[kind];
        b.setSelected(active);
        b.setTextColor(active?GOLD:WHITE);
    }
    void clearCommand() {
        scoutOpen=false; previewTower=-1; signalCount=-1; s.selectedPad=-1; s.order=Order.NONE; confirmSell=false; s.notice=null;
        populate(); sync(true);
    }
    private void setOrder(Order o) {
        s.camera.release();
        scoutOpen=false; previewTower=-1; signalCount=-1; s.selectedPad=-1; s.order=o; s.notice=null; confirmSell=false;
        populate(); sync(true);
    }
    void selectPad(int index) {
        if(s.sheet!=Sheet.NONE) return;
        s.camera.release();
        // A second empty plot carries over the comparison, never the purchase.
        if(!comparing || s.battle.towers[index]!=null)previewTower=-1;
        scoutOpen=false; signalCount=-1; s.selectedPad=index; confirmSell=false; s.order=Order.NONE; s.notice=null;
        s.cues.play(Cues.TAP); populate(); sync(true);
    }
    void point(float x,float y,int pad) {
        if(s.sheet!=Sheet.NONE || s.asleep) return;
        if(scoutOpen && pad<0) { clearCommand(); return; }
        Battle b=s.battle;
        if(s.order==Order.CAMP) {
            if(b.moveCamp(s.rallyPad,x,y)) {
                s.cues.play(Cues.BUILD); s.savePrep(); clearCommand(); s.hint("수비영 집결지를 옮겼습니다.");
            } else s.hint("수비영이 닿는 초록색 길을 선택하세요.");
        } else if(movingOfficer()!=null) {
            Battle.Hero recipient=movingOfficer();
            if(b.orderHero(recipient,x,y)) {
                s.savePrep(); clearCommand(); s.hint(Battle.HERO_NAMES[recipient.type]+" 이동");
            }
        } else if(s.order==Order.SIGNAL) {
            if(b.cast(x,y)) { s.cues.signal(b.signal(),x); clearCommand(); s.hint(b.signal().name+" 발동"); }
            else { signalCount=-1; s.hint("지원 범위에 적이 없습니다. 적이 모인 곳을 누르세요."); }
        } else if(s.order==Order.GUARD) {
            if(b.rally(x,y)) { s.cues.play(Cues.MARCH); clearCommand(); s.hint("창병 2명 출동"); }
        } else if(pad>=0) selectPad(pad);
        else if(s.selectedPad>=0) clearCommand();
        else if(Math.hypot(x-b.hero.x,y-(b.hero.y-14))<34) setOrder(Order.HERO);
        else if(b.ally!=null && Math.hypot(x-b.ally.x,y-(b.ally.y-14))<34)setOrder(Order.ALLY);
    }
    private void charge(Battle.Hero player,OrderMedallion face,boolean ally) {
        boolean live=s.battle.phase==Battle.Phase.WAVE;
        if(face==null || !face.charge(live?player.hits:-1) || player==movingOfficer())return;
        String title=(ally?"부장":s.battle.ally==null?"장수":"주장")+" 이동, "+Battle.HERO_NAMES[player.type];
        choices[ally?2:0].setContentDescription(live?
                title+", "+Battle.HERO_SKILL[player.type]+"까지 "+(4-player.hits)+"회 공격":title);
    }
    void sync(boolean force) {
        if(commands==null || s.battle==null) return;
        Battle b=s.battle; Battle.Phase phase=b.phase;
        String signalName=b.signal().name;
        Battle.Enemy chief=b.boss();
        receiveGrain(b.gainedGrain()-lastReceipt);
        lastReceipt=b.gainedGrain();
        bossBanner.refresh(chief);
        s.updateMusic(chief);
        Battle.Tower selected=s.selectedPad>=0?b.towers[s.selectedPad]:null;
        Battle.Enemy target=b.priorityTarget(selected);
        int kind=target==null?-1:target.kind;
        boolean targetChanged=kind!=targetKind;
        targetKind=kind;
        boolean phaseChange=phase!=previousPhase;
        if(phase==Battle.Phase.PREP && previousPhase==Battle.Phase.WAVE) {
            s.savePrep();
            if(s.order==Order.SIGNAL || s.order==Order.GUARD) {
                board.cancelOrderGesture();
                s.order=Order.NONE; populate(); force=true;
            }
        }
        int aimTargets=board.signalCount();
        boolean aimChanged=aimTargets!=signalCount;
        signalCount=aimTargets;
        boolean wasThreatened=gateThreat!=null;
        gateThreat=b.gateThreat();
        int gateHits=s.order==Order.SIGNAL && gateThreat!=null?b.signalTargets(gateThreat.x,gateThreat.y):0;
        boolean gateHitsChanged=gateHits!=gateSignalCount;
        gateSignalCount=gateHits;
        boolean dangerChanged=wasThreatened!=(gateThreat!=null);
        boolean wasOutside=outside.lead!=null;
        boolean flankChanged=outside.update(s.camera,b);
        boolean flank=gateThreat==null && outside.lead!=null;
        int remaining=b.remaining(), cd=(int)Math.ceil(b.skillCooldown);
        if(signalReady!=null)signalReady.progress(phase==Battle.Phase.WAVE && cd>0?
                1-b.skillCooldown/Battle.SKILL_COOLDOWN:-1);
        charge(b.hero,heroReady,false);
        if(b.ally!=null)charge(b.ally,allyReady,true);
        int aidState=b.aidUsed?2+(int)Math.ceil(b.aidTime):b.counterWindow(chief)?COUNTER_WINDOW:b.aidReady()?1:0;
        boolean aidChanged=aidState!=previousAid;
        Battle.Wagon cart=b.wagon;
        int cartState=cart==null?-1:cart.cargo*8+(cart.arrived?4:0)+(cart.following?2:0)+(cart.threatened?1:0);
        boolean cartChanged=cartState!=previousCart;
        previousCart=cartState;
        int inRange=b.inReach();
        boolean focusChanged=focusShown!=b.focused() || lastInRange!=inRange;
        boolean changed=force || focusChanged || phaseChange || cartChanged || aidChanged || targetChanged || dangerChanged || flankChanged || gateHitsChanged || aimChanged || prevGold!=b.gold || prevWave!=b.wave || prevLives!=b.lives
                || prevRemaining!=remaining || prevCooldown!=cd;
        boolean expiring=s.notice!=null && SystemClock.uptimeMillis()>s.noticeUntil;
        if(!changed && !expiring) return;
        if(selected!=null && (force || phaseChange || targetChanged || focusChanged)) siteName.setText(siteTitle(s.selectedPad,selected));
        scoutEntry.setVisibility(s.selectedPad<0 && (phase==Battle.Phase.PREP || phase==Battle.Phase.WAVE)?View.VISIBLE:View.GONE);
        if(force || phaseChange || aidChanged || prevWave!=b.wave)showAid(b,aidState);
        previousAid=aidState;
        if(expiring) s.notice=null;
        if(prevLives!=b.lives || force || dangerChanged) {
            if(prevLives>b.lives) s.cues.play(Cues.BREACH);
            String value=b.lives+"/"+b.maxLives;
            health.setText(value); health.setContentDescription("성문 "+value);
            health.setTextColor(b.lives<=b.maxLives/3 || gateThreat!=null?0xffffa88e:MINT);
        }
        if(prevGold!=b.gold || force) {
            money.setText(Integer.toString(b.gold)); money.setContentDescription("군량 "+b.gold);
        }
        if(prevWave!=b.wave || force) {
            String value=b.showdown?"결전":b.wave+"/"+b.totalWaves;
            waves.setText(value); waves.setContentDescription("공세 "+value);
        }
        boolean finished=phase==Battle.Phase.WON || phase==Battle.Phase.LOST;
        waveOrder.setVisibility(!finished && (s.selectedPad<0 || gateThreat!=null)?View.VISIBLE:View.GONE);
        s.disabled(marchButton,phase==Battle.Phase.PREP || gateThreat!=null || flank);
        if(force || phaseChange || dangerChanged || wasOutside!=(outside.lead!=null))
            marchButton.setBackground(plate(phase!=Battle.Phase.WAVE || gateThreat!=null?Art.RED:flank?Art.JADE:Art.IRON));
        if(force || prevRemaining!=remaining || phaseChange || dangerChanged || gateHitsChanged || flankChanged) {
            String label=phase!=Battle.Phase.WAVE?"공세 시작":gateThreat!=null?"성문 위험\n잔여 "+remaining:
                    flank?outside.direction()+" "+outside.count()+"명\n잔여 "+remaining:"교전 중  ·  "+remaining;
            marchButton.setText(gateHits>0?"성문 "+signalName+"\n"+gateHits+"명 타격":label);
            inlineMark(marchButton,phase==Battle.Phase.PREP?Art.Mark.MARCH:gateThreat!=null?Art.Mark.WARNING:null,22);
            marchButton.setContentDescription(gateHits>0?"성문 "+signalName+", 선두 주변 "+gateHits+"명 타격":
                    gateThreat!=null?"성문 위험, 접근한 적 보기":flank?"화면 밖 "+outside.direction()+" "+outside.count()+"명, 선두 보기, 잔여 "+remaining+"명":null);
        }
        if(gateThreat!=null && dangerChanged && !force) marchButton.announceForAccessibility("성문에 적이 접근합니다.");
        if(s.selectedPad>=0) {
            Battle.Tower tower=b.towers[s.selectedPad];
            if(comparing && (force || prevGold!=b.gold)) {
                int cost=Battle.BUILD_COST[previewTower],shortage=cost-b.gold;
                String split=narrowPreview?"\n":" ";
                choices[0].setText(shortage>0?shortage+split+"부족":"건설"+split+cost);
                choices[0].setContentDescription(Battle.TOWER_NAMES[previewTower]+" 건설, 군량 "+cost+
                        (shortage>0?", "+shortage+" 부족":""));
                s.disabled(choices[0],shortage<=0);
            } else if(tower==null && (force || prevGold!=b.gold)) {
                for(int slot=0;slot<Battle.QUICK_COUNT;slot++) {
                    int i=s.lineup.get(slot);
                    int cost=Battle.BUILD_COST[i];
                    boolean canBuild=b.gold>=cost;
                    if(force || (prevGold>=cost)!=canBuild)buildFace(choices[i],i,canBuild);
                    if(force && previewTower==i)markPreview(i,true);
                    choices[i].setContentDescription(canBuild?Battle.TOWER_NAMES[i]+" 건설, 군량 "+cost:
                            Battle.TOWER_NAMES[i]+" 사거리 확인, 군량 "+(cost-b.gold)+" 부족");
                }
                siteName.setText(siteTitle(s.selectedPad,null));
            } else if(tower!=null && (force || prevGold!=b.gold)) {
                int cost=b.upgradeCost(s.selectedPad),shortage=cost-b.gold;
                String label=cost<0?"전환\n"+tower.nextTactic():shortage>0?"강화 "+cost+"\n"+shortage+" 부족":"강화 "+cost;
                if(tower.level==2) label=shortage>0 ? Battle.SPECIAL[tower.type]+"\n"+shortage+" 부족" :
                        label+"\n"+Battle.SPECIAL[tower.type];
                choices[0].setText(label);
                choices[0].setContentDescription(cost<0?"전술 전환, 현재 "+tower.tactic()+", "+tower.nextTactic()+
                        " 전환, 군량 소모 없음. "+tower.nextHint():Battle.TOWER_NAMES[tower.type]+
                        " 강화, 군량 "+cost+(shortage>0?", "+shortage+" 부족":"")+
                        (tower.level>=2?", "+Battle.SPECIAL_HINT[tower.type]:""));
                s.disabled(choices[0],cost<0 || shortage<=0);
            }
        } else {
            boolean choosing=phase==Battle.Phase.PREP && s.guardianCount()>0;
            s.disabled(choices[1],choosing || phase==Battle.Phase.WAVE && cd==0);
            s.disabled(choices[3],s.order==Order.CAMP || phase==Battle.Phase.WAVE && !b.guardsCalled);
            if(cart!=null && (force || cartChanged || phaseChange)) {
                Button button=choices[4];
                button.setSelected(cart.following && !cart.arrived);
                button.setText(cart.arrived?"도착":cart.following?"해제":"호위");
                button.setTextColor(cart.threatened?0xffff9f74:cart.following?0xffffeeac:WHITE);
                button.setContentDescription((cart.arrived?"수레 도착":cart.following?"수레 호위 해제":"수레 호위 시작")+
                        ", 남은 짐 "+cart.cargo+", 누적 "+cart.delivered+"짐");
                s.disabled(button,!cart.arrived);
            }
            if(force || phaseChange) {
                boolean cancel=s.order==Order.CAMP || s.order==Order.GUARD;
                choices[3].setText(cancel?"취소":b.guardsCalled?"출동":"창병");
                choices[3].setContentDescription(cancel?(s.order==Order.CAMP?"집결지 이동 취소":"집결 취소"):
                        b.guardsCalled?"창병 출동":"창병 집결");
            }
            if(force || prevCooldown!=cd || phaseChange) {
                boolean recharging=phase==Battle.Phase.WAVE && cd>0;
                if(signalReady!=null)signalReady.chooser(choosing);
                choices[1].setText(recharging?cd+"초":s.order==Order.SIGNAL?"취소":signalName);
                choices[1].setContentDescription(choosing?"봉화 선택, 현재 "+signalName:
                        recharging?signalName+" 지원, "+cd+"초 후 준비":s.order==Order.SIGNAL?"지원 취소":signalName+" 지원");
            }
        }
        String msg;
        int preview=-1;
        if(s.order==Order.SIGNAL && signalCount>=0)
            msg=signalCount==0?"범위 안에 적 없음":signalName+" 범위 안 "+signalCount+"명";
        else if(s.notice!=null) msg=s.notice.toString();
        else if(s.order==Order.CAMP) msg="초록색 길에서 집결지를 고르세요.";
        else if(movingOfficer()!=null) msg=Battle.HERO_NAMES[movingOfficer().type]+"  ·  이동할 위치를 고르세요.";
        else if(s.order==Order.SIGNAL) msg=gateHits>0?"성문 "+signalName+" 또는 타격할 지점을 누르세요.":
                b.signal()==Battle.Signal.BEACON?"적이 모인 곳을 눌러 봉화 지원을 요청하세요.":
                signalName+"  ·  "+b.signal().role+" 지점을 누르세요.";
        else if(s.order==Order.GUARD) msg="막을 길목을 누르세요. 창병 둘이 가까운 진지나 장수에게서 출발합니다.";
        else if(cart!=null && cart.threatened && cart.cargo>0)msg="수레 위험  ·  "+cart.cargo+"짐";
        else if(cart!=null && phase==Battle.Phase.PREP)
            msg=cart.following?"수레 동행  ·  누적 "+cart.delivered+"/9짐":"수레를 눌러 호위하세요.";
        else if(phase==Battle.Phase.PREP && b.mode==Battle.Mode.NIGHT && b.wave==0)
            msg="등불 안 공격 속도 +55%";
        else if(phase==Battle.Phase.PREP && b.canEarnGuardian() && b.postCount()<=Battle.GUARDIAN_LIMIT &&
                s.stars(b.stageIndex)>0 && !s.guardian(b.stageIndex))
            msg=Battle.GUARDIANS[b.stageIndex]+"  ·  터 "+b.postCount()+"/2  ·  무피해";
        else if(phase==Battle.Phase.PREP && b.showdown)
            msg="결전  ·  성문 체력 1";
        else if(b.emptyOpening() && !scoutOpen && s.selectedPad<0) { msg="";preview=OPENING; }
        else if(phase==Battle.Phase.PREP && b.mode.paired() && b.nextBossRoad()<0)
            msg=b.approach(0)+" "+b.nextRoadCount(0)+"명"+(shortHints()?"\n":"  ·  ")+b.approach(1)+" "+b.nextRoadCount(1)+"명";
        else {
            msg="";
            if(!scoutOpen && s.selectedPad<0)preview=b.briefingKind();
        }
        setBriefing(preview);
        boolean showHint=!scoutOpen && s.selectedPad<0 && !msg.isEmpty() && !finished;
        showFocus(b,inRange,!showHint && s.selectedPad<0 && s.order==Order.NONE && !finished);
        message.setVisibility(showHint?View.VISIBLE:View.GONE);
        if(!previousMessage.equals(msg)) {
            message.setText(msg); previousMessage=msg;
            // A compact four-command bar can leave less than ten syllables per row.
            // Use the band above the controls for longer orders without shrinking the type.
            positionHint(msg);
        }
        if(padAccess!=null && (force || prevGold!=b.gold || phaseChange))padAccess.updateLabels();
        previousPhase=phase; prevLives=b.lives; prevGold=b.gold;
        prevWave=b.wave; prevCooldown=cd; prevRemaining=remaining;
        if(board!=null) board.invalidate();
        if(force && padAccess!=null) positionFieldControls();
        else if((phaseChange || dangerChanged) && s.selectedPad>=0) positionSiteMenu();
    }
}
