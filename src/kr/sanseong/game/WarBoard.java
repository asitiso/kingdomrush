package kr.sanseong.game;

import android.graphics.*;
import android.content.Context;
import android.os.SystemClock;
import android.view.*;
import android.view.accessibility.AccessibilityManager;
import android.widget.Button;
import android.widget.FrameLayout;

/** Battlefield rendering and gestures share the same movable, uniformly scaled ground plane. */
final class WarBoard extends View {
    private final BattleHud hud;
    private final CommandScreen s;
    private final FieldCamera camera;
    private float downX,downY,lastX,lastY,pairX,pairY,pairSpan;
    private boolean dragging,multiTouch,tracking;
    private final float slop;
    private long last, lastSync, nextSound;
    private Battle.Effect lastHeard;
    private boolean stopped, frameQueued;
    private final Runnable nextFrame=this::advanceFrame;
    // Keep the gesture alive while the finger crosses a button, but never target the map behind it.
    private boolean aiming,validAim;
    private Battle.Hero heroTouch;
    private Battle.Enemy enemyTouch;
    private float aimX,aimY;
    private final float[] rally=new float[4];
    private final Paint aimPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint countPaint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private int previousHits=-1;
    private String hitsLabel;
    private boolean orderDrag;
    private final android.graphics.Path warningShape=new android.graphics.Path();
    WarBoard(BattleHud control) {
        super(control.s.host);
        hud=control; s=hud.s; camera=s.camera;
        slop=ViewConfiguration.get(s.host).getScaledTouchSlop();
        countPaint.setTextSize(android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP,13,
                getResources().getDisplayMetrics()));
        countPaint.setTypeface(Typeface.DEFAULT_BOLD);
        countPaint.setTextAlign(Paint.Align.CENTER);
        setContentDescription("전장. 지형을 끌면 화면이 움직이고 장수를 끌면 이동을 지시합니다. 두 손가락으로 확대할 수 있습니다. 적을 누르면 집중 공격합니다.");
        setClickable(true);
    }
    @Override protected void onSizeChanged(int w,int h,int ow,int oh) {
        if(w==0||h==0) return;
        hud.frameField(w,h);
    }
    int screenX(float x) { return Math.round(camera.screenX(x)); }
    int screenY(float y) { return Math.round(camera.screenY(y)); }
    void cameraChanged() { hud.positionFieldControls(); invalidate(); }
    int signalCount() { return aiming && validAim && s.order==CommandScreen.Order.SIGNAL ? s.battle.signalTargets(aimX,aimY) : -1; }
    private void updateAim(float x,float y) {
        aimX=camera.worldX(x); aimY=camera.worldY(y);
        validAim=Battle.onField(aimX,aimY) && x>=0 && x<getWidth() && y>=0 && y<getHeight() && !hud.overControls(x,y);
        invalidate();
    }
    boolean previewDrop(float x,float y) {
        orderDrag=aiming=true;
        updateAim(x,y);
        return validAim;
    }
    void endDrop() { if(orderDrag) { orderDrag=aiming=false; invalidate(); } }
    private void targetCount(Canvas c) {
        int hits=signalCount();
        if(hits<0) return;
        if(hits!=previousHits) { hitsLabel=hits+"명"; previousHits=hits; }
        float hw=countPaint.measureText(hitsLabel)*.5f+s.dp(8),hh=countPaint.getTextSize()*.76f;
        float x=Math.max(hw+1,Math.min(getWidth()-hw-1,screenX(aimX)));
        float y=screenY(aimY)-s.dp(51);
        if(y-hh<s.dp(40)) y=screenY(aimY)+s.dp(47);
        aimPaint.setColor(hits>0?0xf57e2b17:0xf42a3b3f); aimPaint.setStyle(Paint.Style.FILL);
        c.drawRoundRect(x-hw,y-hh,x+hw,y+hh,hh,hh,aimPaint);
        countPaint.setColor(hits>0?0xffffda87:Art.MILK);
        c.drawText(hitsLabel,x,y-(countPaint.ascent()+countPaint.descent())*.5f,countPaint);
    }
    void cancelOrderGesture() {
        tracking=aiming=validAim=orderDrag=false; heroTouch=null; enemyTouch=null; invalidate();
    }
    @Override protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        resetClock();
    }
    @Override protected void onDetachedFromWindow() {
        cancelFrame();
        super.onDetachedFromWindow();
    }
    private void cancelFrame() {
        if(frameQueued) removeCallbacks(nextFrame);
        frameQueued=false;
    }
    void stop() { stopped=true; cancelFrame(); }
    void resetClock() {
        last=lastSync=0;
        cancelFrame();
        scheduleFrame(false);
        invalidate();
    }
    private void scheduleFrame(boolean idle) {
        if(frameQueued || stopped || !isAttachedToWindow() || s.asleep) return;
        frameQueued=true;
        if(idle) postOnAnimationDelayed(nextFrame,48);
        else postOnAnimation(nextFrame);
    }
    // A wave may replace the command strip or the entire field. Do that in the animation
    // phase, before Android traverses the child lists for layout and drawing.
    private void advanceFrame() {
        frameQueued=false;
        Battle battle=s.battle;
        if(stopped || battle==null || hud.board!=this || !isAttachedToWindow() || s.asleep) return;
        long now=SystemClock.elapsedRealtimeNanos();
        boolean live=s.sheet==CommandScreen.Sheet.NONE && !s.asleep;
        boolean finishing=s.sheet==CommandScreen.Sheet.RESULT && !s.asleep &&
                SystemClock.uptimeMillis()<s.finishAt;
        Battle.Phase beforePhase=battle.phase;
        if(live && last!=0) {
            float dt=Math.min(.08f,(now-last)/1000000000f);
            int before=battle.hero.hits, second=battle.ally==null?-1:battle.ally.hits;
            battle.update(s.fast?dt*2:dt);
            if(camera.followsCart() && (beforePhase!=battle.phase || battle.wagon==null || battle.wagon.arrived)) {
                // The next wagon starts at the other end of the road. Don't fly back across the map.
                camera.reset(); cameraChanged();
            } else if(camera.track(battle,dt))hud.sitesMoved();
            // Even at double speed a frame cannot contain two hero strikes.
            Battle.Hero featured=before==3 && battle.hero.hits==0?battle.hero:
                    second==3 && battle.ally.hits==0?battle.ally:null;
            if(battle.phase==Battle.Phase.WAVE && featured!=null) {
                s.cues.talent(featured.type,featured.x);
                nextSound=now+165000000L;
            } else if(battle.phase==Battle.Phase.WAVE && now>=nextSound && s.cues.audible()) {
                for(int i=battle.effects.size()-1;i>=0;i--) {
                    Battle.Effect fx=battle.effects.get(i);
                    if(fx==lastHeard || fx.life<fx.maxLife-.08f)break;
                    int sound=fx.soundType();
                    if(sound<4 || sound==6 || sound==Battle.Effect.SPARK || sound==Battle.Effect.THUNDERBOLT ||
                            sound>=Battle.Effect.FIREBIRD && sound<=Battle.Effect.BEAT) {
                        s.cues.field(sound,fx.x); nextSound=now+165000000L; lastHeard=fx; break;
                    }
                }
            }
        }
        if(finishing) {
            if(last!=0)battle.advanceEffects((now-last)/1000000000f);
        } else if(s.sheet==CommandScreen.Sheet.RESULT)battle.effects.clear();
        last=live || finishing?now:0;
        if(live) {
            if(battle.phase==Battle.Phase.WON || battle.phase==Battle.Phase.LOST) {
                s.resolve(); return;
            }
            if(beforePhase!=battle.phase || now-lastSync>=100000000L) {
                lastSync=now; hud.sync(false);
            }
            scheduleFrame(battle.phase!=Battle.Phase.WAVE && !battle.hero.moving() &&
                    (battle.ally==null || !battle.ally.moving()));
        } else if(finishing) scheduleFrame(false);
        invalidate();
    }
    @Override protected void onDraw(Canvas c) {
        Battle battle=s.battle;
        if(stopped || battle==null) return;
        int count=c.save();
        c.translate(camera.screenX(0),camera.screenY(0)); c.scale(camera.scale(),camera.scale());
        s.painter.drawBackdrop(c,battle.mapIndex(),camera.worldX(0),camera.worldY(0),
                camera.worldX(getWidth()),camera.worldY(getHeight()));
        boolean preview=aiming && validAim;
        Battle.Hero heroPreview=preview?hud.movingOfficer():null;
        int selection=s.order==CommandScreen.Order.CAMP?s.rallyPad:s.selectedPad;
        s.painter.draw(c,battle,selection,hud.previewTower(),heroPreview,hud.scoutRoutes(),camera.scale());
        Battle.Enemy danger=hud.gateThreat();
        if(danger!=null && danger!=battle.focused() && battle.phase==Battle.Phase.WAVE && danger.hp>0 && danger.toGate()>0) {
            // A small pennant hangs over the actual leading attacker, clear of its health bar.
            float x=danger.x, y=danger.y-(danger.kind==3?69:danger.kind==2?51:danger.kind==1?47:45);
            aimPaint.setStyle(Paint.Style.FILL); aimPaint.setColor(0xff51342d);
            warningShape.rewind(); warningShape.moveTo(x-7,y-9); warningShape.lineTo(x+7,y-9);
            warningShape.lineTo(x+6,y-2); warningShape.lineTo(x,y+3); warningShape.lineTo(x-6,y-2); warningShape.close();
            c.drawPath(warningShape,aimPaint);
            aimPaint.setStyle(Paint.Style.STROKE); aimPaint.setStrokeWidth(1.4f); aimPaint.setColor(0xffffbc72);
            c.drawPath(warningShape,aimPaint);
            aimPaint.setStrokeWidth(1.8f); c.drawLine(x,y-7,x,y-3,aimPaint);
            aimPaint.setStyle(Paint.Style.FILL); c.drawCircle(x,y-.5f,1,aimPaint);
        }
        if(heroPreview!=null) {
            s.painter.heroOrderPreview(c,battle,heroPreview,aimX,aimY);
        } else if(preview && s.order==CommandScreen.Order.SIGNAL) {
            int hits=signalCount();
            int color=WarPainter.signalColor(battle.signal());
            aimPaint.setStyle(Paint.Style.FILL); aimPaint.setColor(hits>0?color&0x40ffffff:0x20456167);
            c.drawCircle(aimX,aimY,battle.signal().radius,aimPaint);
            aimPaint.setStyle(Paint.Style.STROKE); aimPaint.setColor(hits>0?color:0xffb6c6c1);
            aimPaint.setStrokeWidth(2); c.drawCircle(aimX,aimY,battle.signal().radius,aimPaint);
            if(hits>0) s.painter.signalTargets(c,battle,aimX,aimY);
        } else if(preview && s.order==CommandScreen.Order.CAMP && s.rallyPad>=0) {
            battle.stage.nearestRoad(aimX,aimY,rally);
            s.painter.campFlag(c,rally[0],rally[1],Battle.reaches(battle.towers[s.rallyPad],rally[0],rally[1]));
        } else if(preview && s.order==CommandScreen.Order.GUARD) {
            battle.stage.nearestRoad(aimX,aimY,rally);
            aimPaint.setStyle(Paint.Style.STROKE); aimPaint.setStrokeWidth(2.5f); aimPaint.setColor(0xffb4f4c9);
            c.drawOval(rally[0]-19,rally[1]-9,rally[0]+19,rally[1]+9,aimPaint);
        }
        c.restoreToCount(count);
        hud.drawGrain(c);
        if(preview && s.order==CommandScreen.Order.SIGNAL) targetCount(c);
    }
    @Override public boolean onTouchEvent(MotionEvent e) {
        if(stopped || s.sheet!=CommandScreen.Sheet.NONE) return false;
        switch(e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                camera.release();
                tracking=true; dragging=false; multiTouch=false; pairSpan=0;
                downX=lastX=e.getX(); downY=lastY=e.getY(); aiming=s.order!=CommandScreen.Order.NONE;
                updateAim(downX,downY);
                boolean free=!aiming && !hud.scouting() && s.selectedPad<0;
                heroTouch=free?pickHero(aimX,aimY):null;
                enemyTouch=free?pickEnemy(aimX,aimY):null;
                invalidate(); return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                if(!tracking) return false;
                if(!multiTouch) hud.beginCameraGesture();
                multiTouch=true; dragging=true; aiming=false; heroTouch=null; enemyTouch=null;
                rememberPair(e,-1); invalidate(); return true;
            case MotionEvent.ACTION_MOVE:
                if(!tracking) return false;
                if(e.getPointerCount()>1) {
                    float oldX=pairX,oldY=pairY,oldSpan=pairSpan;
                    rememberPair(e,-1);
                    if(oldSpan>1 && pairSpan>1) {
                        camera.pinch(oldX,oldY,pairX,pairY,pairSpan/oldSpan);
                        cameraChanged();
                    }
                } else if(heroTouch!=null && Math.hypot(e.getX()-downX,e.getY()-downY)>slop) {
                    hud.selectHero(heroTouch); heroTouch=null; enemyTouch=null; aiming=true;
                    updateAim(e.getX(),e.getY());
                } else if(aiming) {
                    updateAim(e.getX(),e.getY());
                } else {
                    if(!dragging && Math.hypot(e.getX()-downX,e.getY()-downY)>slop) {
                        dragging=true; hud.beginCameraGesture();
                    }
                    if(dragging) {
                        camera.pan(e.getX()-lastX,e.getY()-lastY);
                        lastX=e.getX(); lastY=e.getY(); cameraChanged();
                    }
                }
                return true;
            case MotionEvent.ACTION_POINTER_UP:
                if(e.getPointerCount()>2) rememberPair(e,e.getActionIndex());
                else {
                    int remaining=e.getActionIndex()==0?1:0;
                    lastX=e.getX(remaining); lastY=e.getY(remaining); pairSpan=0;
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                tracking=false; heroTouch=null; enemyTouch=null;
                if(aiming) hud.clearCommand();
                aiming=false; invalidate(); return true;
            case MotionEvent.ACTION_UP:
                Battle.Enemy pressed=enemyTouch; enemyTouch=null;
                boolean wasAim=aiming; aiming=false;
                boolean accept=tracking && !multiTouch && !dragging &&
                        (wasAim || Math.hypot(e.getX()-downX,e.getY()-downY)<=slop);
                tracking=false; invalidate();
                if(!accept) return true;
                if(wasAim) {
                    updateAim(e.getX(),e.getY());
                    if(!validAim) { hud.clearCommand(); return true; }
                }
                performClick();
                float x=camera.worldX(e.getX()),y=camera.worldY(e.getY());
                int pad=-1;
                // A facility can be touched on its roof or plinth. In dense clusters nearest wins.
                float limit=Math.max(26,s.dp(24)/camera.scale()),best=limit*limit;
                for(int i=0;i<s.battle.stage.pads.length;i++) {
                    float[] site=s.battle.stage.pads[i];
                    boolean built=s.battle.towers[i]!=null;
                    float dx=x-site[0],dy=y-site[1];
                    // A short vertical central strip includes the roof, even when zoomed in.
                    if(built)dy+=Math.min(39,Math.max(0,-dy));
                    float dist=dx*dx+dy*dy;
                    if(dist<=best){best=dist;pad=i;}
                }
                // Bind a tap to the unit under the finger at DOWN. A passing rider or a wave
                // ending while held must not turn the same gesture into a different order.
                if(!wasAim && pressed!=null) {
                    heroTouch=null;
                    hud.designate(pressed);
                    return true;
                }
                if(!wasAim && hud.tapWagon(x,y,pad<0?Float.MAX_VALUE:best)) {
                    heroTouch=null; return true;
                }
                if(heroTouch!=null) {
                    Battle.Hero player=heroTouch;
                    heroTouch=null;
                    float hx=x-player.x, hy=y-player.y+(player.type==1?24:21);
                    // A short tap on an overlapping plot belongs to the closer centre.
                    // A drag that starts on the commander can still move them off the plot.
                    if(pad<0 || best>hx*hx+hy*hy) { hud.selectHero(player); return true; }
                }
                if(wasAim && s.order==CommandScreen.Order.NONE) return true;
                if(Battle.onField(x,y)) hud.point(x,y,pad);
                else if(wasAim) hud.clearCommand();
                return true;
            default:return true;
        }
    }
    private Battle.Enemy pickEnemy(float x,float y) {
        Battle b=s.battle;
        if(b.phase!=Battle.Phase.WAVE)return null;
        // Leave props and orders with the closest visible centre. A drag still belongs
        // to the officer or the camera. Road contacts extend a little below each sprite.
        float limit=Math.max(23,s.dp(21)/camera.scale()),best=limit*limit;
        if(heroTouch!=null) {
            float dx=x-heroTouch.x,dy=y-heroTouch.y+(heroTouch.type==1?24:21);
            best=Math.min(best,dx*dx+dy*dy);
        }
        if(b.wagon!=null && !b.wagon.arrived) {
            float dx=x-b.wagon.x,dy=y-b.wagon.y+20;
            best=Math.min(best,dx*dx+dy*dy);
        }
        for(int i=0;i<b.towers.length;i++) {
            float[] p=b.stage.pads[i];
            float dx=x-p[0],dy=y-p[1];
            if(b.towers[i]!=null)dy+=Math.min(39,Math.max(0,-dy));
            best=Math.min(best,dx*dx+dy*dy);
        }
        Battle.Enemy pick=null;
        for(Battle.Enemy e:b.enemies) {
            if(e.hp<=0 || e.toGate()<=0)continue;
            float spriteHeight=b.flying(e)?30:e.kind==3?27:e.kind==2?20:17;
            float dx=x-e.x,dy=y-e.y+spriteHeight;
            if(e.kind==3)dy=Math.copySign(Math.max(0,Math.abs(dy)-10),dy);
            float distance=dx*dx+dy*dy;
            if(distance<best) {pick=e;best=distance;}
        }
        return pick;
    }
    private Battle.Hero pickHero(float x,float y) {
        Battle.Hero main=s.battle.hero, second=s.battle.ally;
        float first=heroDistance(main,x,y);
        if(second!=null) {
            float other=heroDistance(second,x,y);
            if(other<=1 && other<first)return second;
        }
        return first<=1?main:null;
    }
    private float heroDistance(Battle.Hero hero,float x,float y) {
        // Match the painted body at high zoom and keep a finger-sized target in the overview.
        float rx=Math.max(s.dp(24)/camera.scale(),hero.type==1?29:23);
        float ry=Math.max(s.dp(24)/camera.scale(),hero.type==1?28:26);
        float dx=(x-hero.x)/rx,dy=(y-hero.y+(hero.type==1?24:21))/ry;
        return dx*dx+dy*dy;
    }
    private void rememberPair(MotionEvent e,int skip) {
        int first=skip==0?1:0,second=first+1;
        if(second==skip) second++;
        float ax=e.getX(first),ay=e.getY(first),bx=e.getX(second),by=e.getY(second);
        pairX=(ax+bx)/2; pairY=(ay+by)/2; pairSpan=(float)Math.hypot(bx-ax,by-ay);
    }
    @Override public boolean performClick() { super.performClick(); return true; }

    /** Expose sites to TalkBack/keyboard. Normal touch goes through to nearest-site hit testing,
     * so overlapping accessibility targets cannot steal field taps or targeting gestures. */
    final class AccessPads extends FrameLayout {
        final Button[] sites;
        final AccessibilityManager accessibility;
        AccessPads() {
            super(s.host);
            accessibility=(AccessibilityManager)s.host.getSystemService(Context.ACCESSIBILITY_SERVICE);
            sites=new Button[s.battle.towers.length];
            setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            for(int i=0;i<sites.length;i++) {
                final int pad=i;
                Button b=sites[i]=new Button(s.host);
                b.setStateListAnimator(null); b.setPadding(0,0,0,0);
                b.setMinWidth(0); b.setMinHeight(0); b.setMinimumWidth(0); b.setMinimumHeight(0);
                android.graphics.drawable.GradientDrawable focus=new android.graphics.drawable.GradientDrawable();
                focus.setColor(0x2035d4ac); focus.setStroke(s.dp(2),0xff9affdb); focus.setCornerRadius(s.dp(6));
                android.graphics.drawable.StateListDrawable states=new android.graphics.drawable.StateListDrawable();
                states.addState(new int[]{android.R.attr.state_focused},focus);
                states.addState(new int[0],new android.graphics.drawable.ColorDrawable(0));
                b.setBackgroundTintList(null); b.setBackground(states); b.setFocusable(true);
                b.setOnClickListener(v->{
                    float[] spot=s.battle.stage.pads[pad];
                    hud.point(spot[0],spot[1],pad);
                });
                addView(b,new LayoutParams(s.dp(48),s.dp(48)));
            }
            updateLabels();
        }
        void updateLabels() {
            for(int i=0;i<sites.length;i++) {
                Battle.Tower t=s.battle.towers[i];
                sites[i].setSelected(i==s.selectedPad);
                sites[i].setContentDescription((i+1)+"번 터 · "+
                        (t==null?s.battle.canAffordSite()?"진지 건설":"진지 건설, 군량 부족":
                                Battle.TOWER_NAMES[t.type]+" "+t.level+"단계"+
                                (t.level==Battle.MAX_LEVEL?" "+t.tactic():s.battle.upgradeReady(i)?
                                        ", 강화 가능, 군량 "+s.battle.upgradeCost(i):"")));
            }
        }
        @Override protected void onLayout(boolean changed,int l,int t,int r,int b) { placeSites(); }
        void placeSites() {
            int half=s.dp(24);
            for(int i=0;i<sites.length;i++) {
                float[] spot=s.battle.stage.pads[i];
                int x=screenX(spot[0]),y=screenY(spot[1]);
                sites[i].layout(x-half,y-half,x+half,y+half);
            }
        }
        @Override public boolean dispatchTouchEvent(MotionEvent event) {
            return accessibility!=null && accessibility.isTouchExplorationEnabled() && super.dispatchTouchEvent(event);
        }
    }
}
