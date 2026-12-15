package kr.sanseong.game;

import android.content.SharedPreferences;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Build;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.*;
import android.widget.*;

/** Screen navigation, native controls and the saved campaign. Battle alone owns combat state. */
final class CommandScreen extends FrameLayout {
    enum Page { TITLE, CAMPAIGN, GUIDE, FIELD, FINALE, RECORDS, GUARDIANS }
    enum Ending {
        STANDARD("노을","안시성의 노을","redstandard",Art.FLAG),
        MORNING("아침","네 산성의 아침","triumph",Art.SEAL),
        NIGHT("등불","두 길의 등불","lanterns",Art.FLAG),
        FEAST("연회","여섯 장수의 귀환","homecoming",Art.STAR),
        SPRING("봄날","성안의 봄날","springfair",Art.INNER_SEAL),
        HARVEST("달맞이","달맞이 잔치","harvest",Art.MOON),
        STARS("사신","사신이 깨어난 밤","starsrise",Art.GUARDIAN+2);
        final String button,title,file;
        final int token;
        Ending(String button,String title,String file,int token) {
            this.button=button; this.title=title; this.file=file; this.token=token;
        }
    }
    enum Sheet { NONE, PAUSE, RESULT, RESTART, REPLACE, HEROES, SOUND, SIGNALS, DRILL, LINEUP, OPENING, BESTIARY }
    enum Order { NONE, HERO, ALLY, SIGNAL, GUARD, CAMP }
    static final int FULL = LayoutParams.MATCH_PARENT, WRAP = LayoutParams.WRAP_CONTENT;
    static final int WHITE = Art.MILK, MUTED = Art.PALE, GOLD = Art.GOLD, MINT = Art.MINT;
    final GameActivity host;
    final SharedPreferences prefs;
    final Art art;
    WarPainter painter;
    private Battle previousBreach;
    private Page shown;
    private Sheet shownSheet;
    private long shownAt;
    final Cues cues;
    final Menus menus;
    final BattleHud hud;
    Battle.Lineup lineup;
    Battle.Lineup draft;
    boolean useRecommended;
    int bookFront,bookEntry,scoutReturn;
    int trialType=Battle.EMBER,trialStance;
    final FrameLayout safe;
    final FieldCamera camera=new FieldCamera();
    Page page = Page.TITLE, guideReturn = Page.TITLE;
    Sheet sheet = Sheet.NONE;
    Order order = Order.NONE;
    Battle battle, saved;
    int chapter, selectedPad = -1, guidePage, heroType,allyType=-1;
    int pendingLead,pendingAlly,drillType;
    boolean editAlly;
    int rallyPad=-1,joined=-1;
    boolean fast, asleep, finishedCollection, newGuardian;
    Ending ending=Ending.MORNING;
    long finishAt;
    Battle.Mode mode=Battle.Mode.CAMPAIGN;
    CharSequence notice;
    long noticeUntil;
    int safeLeft, safeTop, safeRight, safeBottom, gestureBottom, gestureRight;
    private boolean queued, closed, turned;
    private int cutL,cutT,cutR,cutB,gesture;

    CommandScreen(GameActivity activity, Bundle state) {
        super(activity);
        host = activity;
        prefs = activity.getSharedPreferences("sanseong.first-campaign", 0);
        lineup=new Battle.Lineup(prefs.getString("lineup",""));
        art = new Art(host);
        painter = new WarPainter(host);
        cues = new Cues(host, prefs);
        menus = new Menus(this); hud = new BattleHud(this);
        safe = new FrameLayout(host);
        setBackgroundColor(Art.INK);
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        safe.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        // The first page is assembled after layout reports its usable size. Keep the
        // launch image for that frame, without waiting for any battlefield assets.
        getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener() {
            @Override public boolean onPreDraw() {
                if(queued && getChildCount()==0 && !closed)return false;
                getViewTreeObserver().removeOnPreDrawListener(this);
                return true;
            }
        });
        migrateSave();
        saved = recentSave();
        heroType = validHero(prefs.getInt("commander",0));
        if (saved != null) { chapter=saved.stageIndex; mode=saved.mode; adopt(saved); }
        else chapter = unlocked();
        if (state != null) {
            String name = state.getString("view", "");
            chapter = Math.max(0, Math.min(3, state.getInt("chapter", chapter)));
            int kind=state.getInt("mode",state.getBoolean("showdown",false)?1:0);
            mode=kind>=0 && kind<Battle.Mode.values().length && playable(chapter,Battle.Mode.values()[kind]) ?
                    Battle.Mode.values()[kind] : Battle.Mode.CAMPAIGN;
            heroType=validHero(state.getInt("hero",heroType));
            allyType=companion(state.getInt("ally",-1));
            if("FIELD".equals(name) && state.containsKey("resultWon")) {
                heroType=validHero(state.getInt("resultHero",0));
                allyType=companion(allyType);
                battle=new Battle(chapter,heroType,mode,allyType);
                joined=state.getInt("joined",-1);
                finishedCollection=state.getBoolean("collection",false) && allHonors();
                newGuardian=state.getBoolean("newGuardian",false) && guardian(chapter);
                battle.phase=state.getBoolean("resultWon")?Battle.Phase.WON:Battle.Phase.LOST;
                battle.lives=Math.max(0,Math.min(battle.maxLives,state.getInt("resultLives",0)));
                battle.wave=Math.max(0,Math.min(battle.totalWaves,state.getInt("resultWave",0)));
                battle.kills=Math.max(0,state.getInt("resultKills",0));
                battle.breachKind=state.getInt("breach",-1);
                battle.breachRoad=state.getInt("breachRoad",-1);
                if(battle.wagon!=null)battle.wagon.delivered=Math.max(0,Math.min(9,state.getInt("delivered",0)));
                page=Page.FIELD; sheet=Sheet.RESULT; heroType=battle.heroType;
            } else if ("FIELD".equals(name) && (battle=currentSave())!=null) {
                page = Page.FIELD; sheet = Sheet.PAUSE;
                heroType=battle.heroType;
            } else if ("CAMPAIGN".equals(name) || "FIELD".equals(name)) page = Page.CAMPAIGN;
            else if ("RECORDS".equals(name))page=Page.RECORDS;
            else if ("GUARDIANS".equals(name) && stars(0)>0)page=Page.GUARDIANS;
            else if ("FINALE".equals(name) && (storyComplete() || allSeals() || allFlags() || sideComplete() || guardianCount()==4)) {
                ending=storyComplete()?Ending.STANDARD:allSeals()?Ending.MORNING:allFlags()?Ending.NIGHT:sideComplete()?Ending.HARVEST:Ending.STARS;
                for(Ending option:Ending.values())
                    if(option.name().equals(state.getString("ending","")) && earned(option))ending=option;
                page=Page.FINALE;
            }
            else if ("GUIDE".equals(name)) {
                page=Page.GUIDE;
                guidePage=Math.max(-1,Math.min(menus.guideCount()-1,state.getInt("guide",-1)));
                if(state.getBoolean("guideFromBattle",false) && (battle=currentSave())!=null) {
                    guideReturn=Page.FIELD;
                    heroType=battle.heroType;
                }
            }
            if(battle!=null) {
                adopt(battle);
                battle.equip(preferredSignal());
                fast=prefs.getBoolean("fast",false);
                if(!state.getBoolean("cameraHome",false))camera.restore(state.getFloat("cameraX",480),
                    state.getFloat("cameraY",221),state.getFloat("cameraZoom",1));
            }
        }
        setOnApplyWindowInsetsListener((v, insets) -> {
            int l=0,t=0,r=0,b=0;
            if (Build.VERSION.SDK_INT >= 28 && insets.getDisplayCutout()!=null) {
                DisplayCutout cut = insets.getDisplayCutout();
                l=cut.getSafeInsetLeft(); t=cut.getSafeInsetTop();
                r=cut.getSafeInsetRight(); b=cut.getSafeInsetBottom();
            }
            int bottom=0;
            if(Build.VERSION.SDK_INT>=30) bottom=insets.getInsets(WindowInsets.Type.mandatorySystemGestures()).bottom;
            else if(Build.VERSION.SDK_INT>=29) bottom=insets.getMandatorySystemGestureInsets().bottom;
            cutL=l; cutT=t; cutR=r; cutB=b; gesture=Math.max(0,bottom-b);
            applyScreenInsets();
            return insets;
        });
    }
    void turnScreen(boolean turn) {
        if(turned==turn)return;
        turned=turn;
        applyScreenInsets();
    }
    private void applyScreenInsets() {
        // A clockwise quarter turn puts the navigation gesture edge on the logical right.
        int l=turned?cutT:cutL, t=turned?cutR:cutT;
        int r=turned?cutB:cutR, b=turned?cutL:cutB;
        int below=turned?0:gesture, end=turned?gesture:0;
        if(l!=safeLeft || t!=safeTop || r!=safeRight || b!=safeBottom || below!=gestureBottom || end!=gestureRight) {
            safeLeft=l; safeTop=t; safeRight=r; safeBottom=b; gestureBottom=below; gestureRight=end; deferLayout();
        }
    }
    @Override protected void onSizeChanged(int w,int h,int oldw,int oldh) {
        super.onSizeChanged(w,h,oldw,oldh); deferLayout();
    }
    private void deferLayout() {
        if (queued) return;
        queued = true;
        post(() -> { queued=false; if(getWidth()>0 && getHeight()>0) rebuild(); });
    }
    void remember(Bundle state) {
        state.putString("view", page.name()); state.putInt("chapter", chapter);
        state.putString("ending",ending.name());
        state.putBoolean("collection",finishedCollection);
        state.putBoolean("newGuardian",newGuardian);
        state.putInt("hero",heroType); state.putInt("mode",mode.ordinal());
        state.putInt("ally",allyType);
        state.putInt("guide",guidePage);
        state.putBoolean("guideFromBattle",page==Page.GUIDE && guideReturn==Page.FIELD);
        if(battle!=null) {
            state.putFloat("cameraX",camera.centerX()); state.putFloat("cameraY",camera.centerY());
            state.putFloat("cameraZoom",camera.zoom()); state.putBoolean("cameraHome",camera.atHome());
        }
        if(battle!=null && (battle.phase==Battle.Phase.WON || battle.phase==Battle.Phase.LOST)) {
            state.putBoolean("resultWon",battle.phase==Battle.Phase.WON);
            state.putInt("resultHero",battle.heroType);
            state.putInt("joined",joined);
            state.putInt("resultLives",battle.lives); state.putInt("resultKills",battle.kills);
            state.putInt("resultWave",battle.wave);
            state.putInt("breach",battle.breachKind);
            state.putInt("breachRoad",battle.breachRoad);
            if(battle.wagon!=null)state.putInt("delivered",battle.wagon.delivered);
        }
    }
    void suspendGame() {
        if(sheet==Sheet.SOUND) cues.saveLevels();
        asleep=true; cues.pause();
        if (page == Page.FIELD && battle!=null && sheet!=Sheet.RESULT) {
            if(battle.phase==Battle.Phase.WON || battle.phase==Battle.Phase.LOST) {
                if(sheet==Sheet.RESTART) { sheet=Sheet.RESULT; rebuild(); }
                else resolve();
                return;
            }
            if (battle.phase == Battle.Phase.PREP) savePrep();
            sheet=Sheet.PAUSE; order=Order.NONE; selectedPad=-1;
            if (getWidth()>0) rebuild();
        }
    }
    void wake() {
        asleep=false; cues.wake();
        if(hud.board!=null)hud.board.resetClock();
        if((sheet==Sheet.DRILL || sheet==Sheet.LINEUP || sheet==Sheet.BESTIARY) && getWidth()>0)rebuild();
        else if(getWidth()>0)prepareMap();
    }
    void soundOptions() { sheet=Sheet.SOUND; rebuild(); }
    void updateMusic(Battle.Enemy boss) {
        if(sheet==Sheet.RESULT) cues.scene(Cues.END);
        else if(page==Page.FIELD && sheet!=Sheet.NONE && sheet!=Sheet.SOUND) cues.scene(Cues.WAIT);
        else if(page==Page.FIELD && battle!=null && battle.phase==Battle.Phase.WAVE)
            cues.scene(boss==null?Cues.BATTLE:Cues.CHIEF);
        else cues.scene(Cues.REST);
    }
    void close() {
        asleep=true;
        closed=true;
        cues.close();
    }
    int dp(float n) { return (int)(n*getResources().getDisplayMetrics().density+.5f); }
    int widthDp() { return Math.round((getWidth()-safeLeft-safeRight)/getResources().getDisplayMetrics().density); }
    int heightDp() { return Math.round((getHeight()-safeTop-safeBottom)/getResources().getDisplayMetrics().density); }
    boolean compact() { return heightDp()<345 || widthDp()<640; }
    int unlocked() {
        for(int i=0;i<3;i++) if(stars(i)==0) return i;
        return 3;
    }
    int stars(int i) { return Math.max(0,Math.min(3,prefs.getInt("stars."+i,0))); }
    boolean conquered(int i) { return prefs.getBoolean("seal."+i,false); }
    int defended(int i) { return Math.max(0,Math.min(5,prefs.getInt("twin."+i,0))); }
    int siegeBest(int i) { return Math.max(0,Math.min(3,prefs.getInt("siege."+i,0))); }
    int sideBest(int i,Battle.Mode kind) {
        if(!kind.sideStory())return 0;
        return Math.max(0,Math.min(kind==Battle.Mode.CONVOY?9:5,prefs.getInt(kind.key+"best."+i,0)));
    }
    int sideCount() {
        int count=0;
        for(int i=0;i<Battle.STAGES.length;i++) {
            if(sideBest(i,Battle.Mode.CONVOY)>0)count++;
            if(sideBest(i,Battle.Mode.NIGHT)>0)count++;
        }
        return count;
    }
    boolean sideComplete() { return sideCount()==Battle.STAGES.length*2; }
    void flipCampaign() {
        int index=stars(chapter)>0?chapter:Math.min(chapter,Math.max(0,unlocked()-1));
        if(mode.sideStory())selectFront(index,Battle.Mode.CAMPAIGN);
        else if(stars(index)>0)selectFront(index,sideBest(index,Battle.Mode.CONVOY)>0 &&
                sideBest(index,Battle.Mode.NIGHT)==0?Battle.Mode.NIGHT:Battle.Mode.CONVOY);
        rebuild();
    }
    boolean encircled(int i) { return conquered(i) && defended(i)>0; }
    boolean playable(int i,Battle.Mode kind) {
        return i>=0 && i<=unlocked() && (kind==Battle.Mode.CAMPAIGN ||
                stars(i)>0 && (kind!=Battle.Mode.SIEGE || encircled(i)));
    }
    boolean storyComplete() {
        for(int i=0;i<Battle.STAGES.length;i++)if(stars(i)==0)return false;
        return true;
    }
    // Use the same indices as Battle.map. A saved defense always takes priority on the title.
    int nextMission() {
        for(Battle.Mode kind:Battle.Mode.values())for(int i=0;i<Battle.STAGES.length;i++) {
            boolean done=kind==Battle.Mode.CAMPAIGN?stars(i)>0:kind==Battle.Mode.SHOWDOWN?conquered(i):
                    kind==Battle.Mode.PINCER?defended(i)>0:kind==Battle.Mode.SIEGE?siegeBest(i)>0:sideBest(i,kind)>0;
            if(!done && playable(i,kind))return kind.ordinal()*Battle.STAGES.length+i;
        }
        return -1;
    }
    void showMission(int map) {
        battle=null;
        if(map<0) { go(Page.RECORDS);return; }
        selectFront(map%Battle.STAGES.length,Battle.Mode.values()[map/Battle.STAGES.length]);
        go(Page.CAMPAIGN);
    }
    int nextSide() {
        int start=chapter*2+(mode==Battle.Mode.NIGHT?1:0);
        for(int j=1;j<=Battle.STAGES.length*2;j++) {
            int at=(start+j)%(Battle.STAGES.length*2);
            if(stars(at/2)>0 && sideBest(at/2,at%2==0?Battle.Mode.CONVOY:Battle.Mode.NIGHT)==0)return at;
        }
        return -1;
    }
    int nextSiege() {
        for(int j=1;j<Battle.STAGES.length;j++) {
            int index=(chapter+j)%Battle.STAGES.length;
            if(playable(index,Battle.Mode.SIEGE) && siegeBest(index)==0)return index;
        }
        return -1;
    }
    boolean allSieges() {
        for(int i=0;i<Battle.STAGES.length;i++)if(siegeBest(i)==0)return false;
        return true;
    }
    boolean allSeals() {
        for(int i=0;i<Battle.STAGES.length;i++) if(!conquered(i))return false;
        return true;
    }
    boolean allFlags() {
        for(int i=0;i<Battle.STAGES.length;i++) if(defended(i)==0)return false;
        return true;
    }
    boolean allHonors() {
        if(!allSeals() || !allFlags())return false;
        for(int i=0;i<Battle.STAGES.length;i++)if(stars(i)<3)return false;
        return true;
    }
    boolean guardian(int front) {return prefs.getBoolean("guardian."+front,false);}
    boolean unlocked(Battle.Signal choice) {
        return choice!=null && (choice==Battle.Signal.BEACON || guardian(choice.guardian()));
    }
    private Battle.Signal preferredSignal() {
        String preference=prefs.getString("signal","");
        for(Battle.Signal choice:Battle.Signal.values())
            if(choice.name().equals(preference) && unlocked(choice))return choice;
        return Battle.Signal.BEACON;
    }
    void chooseSignal(Battle.Signal choice) {
        if(sheet!=Sheet.SIGNALS || battle==null || !unlocked(choice) || !battle.equip(choice))return;
        prefs.edit().putString("signal",choice.name()).apply();
        unpause();
        hint(choice.name+"  ·  "+choice.role);
    }
    int guardianCount() {
        int count=0;
        for(int i=0;i<Battle.STAGES.length;i++)if(guardian(i))count++;
        return count;
    }
    boolean earned(Ending scene) {
        if(scene==Ending.STANDARD)return storyComplete();
        if(scene==Ending.STARS)return guardianCount()==Battle.STAGES.length;
        if(scene==Ending.HARVEST)return sideComplete();
        if(scene==Ending.SPRING)return allSieges();
        return scene==Ending.FEAST?allHonors():scene==Ending.NIGHT?allFlags():allSeals();
    }
    void finale(Ending scene) {
        if(!earned(scene))return;
        ending=scene;
        if(mode.sideStory()!=(scene==Ending.HARVEST))
            selectFront(chapter,scene==Ending.HARVEST?Battle.Mode.CONVOY:Battle.Mode.CAMPAIGN);
        battle=null;
        go(Page.FINALE);
    }
    boolean available(int hero) {
        if(hero<0 || hero>=Battle.HERO_NAMES.length)return false;
        if(hero<Battle.LOTUS)return hero<2 || stars(hero-2)>0;
        Battle.Mode reward=hero==Battle.LOTUS?Battle.Mode.CONVOY:Battle.Mode.NIGHT;
        for(int i=0;i<Battle.STAGES.length;i++)if(sideBest(i,reward)>0)return true;
        return false;
    }
    String unlockHint(int hero) {
        if(hero==Battle.LOTUS)return "호송 승리";
        if(hero==Battle.LANTERN)return "야습 승리";
        return Battle.STAGES[hero-2].faction+" 승리";
    }
    private int validHero(int hero) { return available(hero)?hero:0; }
    private int companion(int preferred) {
        if(!mode.paired())return -1;
        return available(preferred) && preferred!=heroType?preferred:Battle.defaultAlly(heroType);
    }
    private void adopt(Battle record) {
        heroType=record.heroType;
        allyType=record.ally==null?-1:record.ally.type;
    }
    boolean sameTeam(Battle record) {
        return record.heroType==heroType && (record.ally==null?allyType==-1:record.ally.type==allyType);
    }
    /** A single owner for the painter, including its shared canvas, lazy bitmap cache and brushes.
     * During preparation only the loader may touch it. Rapid selections coalesce into the current
     * destination on return, without keeping a queue or waiting from a UI callback. */
    private int desiredMap() {
        if(page==Page.FIELD)return battle.mapIndex();
        if(asleep)return -1;
        if(page==Page.CAMPAIGN)return chapter+mode.ordinal()*Battle.STAGES.length;
        if(page==Page.TITLE)return saved==null?nextMission():saved.mapIndex();
        return -1;
    }
    private void prepareMap() {
        if(closed || painter==null)return;
        int map=desiredMap();
        if(map<0 || painter.prepared(map))return;
        WarPainter loading=painter;
        painter=null;
        new Thread(()->{
            loading.prepareChapter(map);
            host.runOnUiThread(()->{
                if(closed)return;
                painter=loading;
                if(page==Page.FIELD && loading.prepared(battle.mapIndex()))rebuild();
                else prepareMap();
            });
        },"Sanseong-map").start();
    }
    private void arrival() {
        int map=battle.mapIndex();
        Bitmap scene=mode==Battle.Mode.CAMPAIGN?art.front(host,chapter):art.pass(host,map);
        addView(new Backdrop(scene,true),0,new LayoutParams(FULL,FULL));
        int inset=dp(compact()?16:32);
        LinearLayout panel=stack(false);
        panel.setGravity(Gravity.CENTER_VERTICAL);
        panel.setPadding(inset,inset,inset,inset);
        TextView chapterName=label(battle.stage.faction+" 전선   ·   "+mode.title,15,GOLD,true);
        TextView name=label(battle.stage.region,compact()?25:32,WHITE,true);
        panel.addView(chapterName); gap(panel,7);
        panel.addView(name); gap(panel,16);
        LinearLayout progress=stack(true);
        progress.setGravity(Gravity.CENTER_VERTICAL);
        progress.addView(new ProgressBar(host,null,android.R.attr.progressBarStyleSmall),lp(22,22));
        gap(progress,8);
        TextView note=label("전장 준비 중",14,WHITE,false);
        note.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        progress.addView(note); panel.addView(progress);
        safe.addView(panel,bounded(WRAP,WRAP,Gravity.START|Gravity.CENTER_VERTICAL));
    }
    @Override protected void dispatchDraw(Canvas c) {
        super.dispatchDraw(c);
        if(page==Page.FIELD && hud.board==null) { shown=null; return; }
        if(shown!=page || shownSheet!=sheet) {
            shown=page;
            shownSheet=sheet;
            shownAt=android.os.SystemClock.uptimeMillis();
        }
    }
    @Override public boolean dispatchTouchEvent(MotionEvent event) {
        // A second tap queued during a page or dialog change belongs to the old screen.
        if(page==Page.FIELD && hud.board==null)return true;
        if(event.getActionMasked()==MotionEvent.ACTION_DOWN &&
                (shown!=page || shownSheet!=sheet || event.getEventTime()<shownAt))return true;
        return super.dispatchTouchEvent(event);
    }
    void rebuild() {
        if(closed)return;
        hud.detach(); safe.removeAllViews(); removeAllViews();
        prepareMap();
        boolean arriving=page==Page.FIELD && painter==null;
        if(!arriving)art.prepare(host,page,sheet);
        if(page==Page.FINALE) {
            addView(menus.epilogue(),new LayoutParams(FULL,FULL));
        } else if(!arriving && (page!=Page.FIELD || safeLeft+safeTop+safeRight+safeBottom>0)) {
            Bitmap backdrop=page==Page.TITLE?art.title(host):art.front(host,chapter);
            addView(new Backdrop(backdrop,page==Page.TITLE),new LayoutParams(FULL,FULL));
        }
        LayoutParams area=new LayoutParams(FULL,FULL);
        area.setMargins(safeLeft,safeTop,safeRight,safeBottom);
        addView(safe,area);
        if(arriving) { shown=null; arrival(); return; }
        switch(page) {
            case TITLE: menus.title(); break;
            case CAMPAIGN: menus.campaign(); break;
            case RECORDS: new Honors(this).show(); break;
            case GUARDIANS: menus.guardians(); break;
            case GUIDE: menus.guide(); break;
            case FINALE: menus.finale(); break;
            case FIELD:
                battle.shortcuts(lineup);
                hud.show();
                if(previousBreach!=null) { hud.recallBreach(previousBreach); previousBreach=null; }
                break;
        }
        if(sheet!=Sheet.NONE) menus.modal();
        updateMusic(battle!=null?battle.boss():null);
    }
    private final class Backdrop extends View {
        final Bitmap image; final boolean title;
        final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);
        Backdrop(Bitmap img,boolean isTitle) { super(host); image=img; title=isTitle; }
        @Override protected void onSizeChanged(int w,int h,int ow,int oh) {
            if (w>0) brush.setShader(new LinearGradient(0,0,w,0,
                    title?new int[]{0xe8091c26,0xb50d222a,0x100d222a,0x000d222a}
                         :new int[]{0xed0a1e27,0xd1152b30,0xc518252b,0xe40c1d24},
                    new float[]{0,.32f,.65f,1},Shader.TileMode.CLAMP));
        }
        @Override protected void onDraw(Canvas c) {
            art.cover(c,image,getWidth(),getHeight(),.65f); c.drawRect(0,0,getWidth(),getHeight(),brush);
        }
    }
    GradientDrawable panel(int color,int stroke,float radius) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius));
        if(stroke!=0) d.setStroke(dp(1),stroke); return d;
    }
    LinearLayout stack(boolean horizontal) {
        LinearLayout l=new LinearLayout(host);
        l.setOrientation(horizontal?LinearLayout.HORIZONTAL:LinearLayout.VERTICAL);
        if(horizontal) l.setBaselineAligned(false);
        return l;
    }
    void pad(View v,int l,int t,int r,int b) { v.setPadding(dp(l),dp(t),dp(r),dp(b)); }
    LinearLayout.LayoutParams lp(int w,int h) {
        return new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h));
    }
    void grow(LinearLayout parent, View child, float weight) {
        boolean row=parent.getOrientation()==LinearLayout.HORIZONTAL;
        parent.addView(child,new LinearLayout.LayoutParams(row?0:FULL,row?FULL:0,weight));
    }
    void gap(LinearLayout parent,int size) { parent.addView(new Space(host),lp(size,size)); }
    TextView label(String text,float sp,int color,boolean bold) {
        TextView t=new TextView(host);
        t.setText(text); t.setTextColor(color); t.setTextSize(TypedValue.COMPLEX_UNIT_SP,Math.max(13,sp));
        t.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        t.setIncludeFontPadding(false);
        t.setGravity(Gravity.CENTER_VERTICAL|Gravity.START);
        return t;
    }
    void single(TextView t) { t.setSingleLine(true); t.setEllipsize(TextUtils.TruncateAt.END); }
    Button button(String text,int type,Runnable action) {
        Button b=new Button(host);
        b.setAllCaps(false); b.setStateListAnimator(null); b.setMinWidth(0); b.setMinimumWidth(0);
        b.setMinHeight(dp(48)); b.setMinimumHeight(dp(48)); b.setIncludeFontPadding(false);
        b.setText(text); b.setTextColor(type==Art.PAPER?0xff382719:WHITE);
        b.setTypeface(Typeface.create("sans-serif-medium",Typeface.NORMAL));
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP,compact()?14:16);
        b.setGravity(Gravity.CENTER); b.setMaxLines(2); pad(b,9,1,9,1);
        b.setBackgroundTintList(null); b.setBackground(new InsetDrawable(art.fieldPlate(type),0,dp(3),0,dp(3)));
        b.setOnClickListener(v -> { cues.play(Cues.TAP); action.run(); });
        return b;
    }
    void disabled(Button b,boolean enabled) {
        if(b.isEnabled()!=enabled) b.setEnabled(enabled);
        float alpha=enabled?1f:.78f;
        if(b.getAlpha()!=alpha) b.setAlpha(alpha);
    }
    FrameLayout.LayoutParams bounded(int w,int h,int gravity) {
        return new FrameLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h),gravity);
    }
    void go(Page next) {
        if(next!=Page.FIELD)previousBreach=null;
        page=next; sheet=Sheet.NONE; notice=null; order=Order.NONE; selectedPad=-1; rebuild();
    }
    void help() {
        guideReturn=page;
        guidePage=page==Page.FIELD?Menus.fieldLesson(mode):-1;
        go(Page.GUIDE);
    }
    void closeGuide() {
        if(guideReturn==Page.FIELD && battle!=null) {
            page=Page.FIELD; sheet=Sheet.PAUSE; rebuild();
        } else go(Page.TITLE);
    }
    private String slot(int index,Battle.Mode mode) { return mode.key+index; }
    private void migrateSave() {
        String old=prefs.getString("checkpoint",null);
        if(old==null) return;
        Battle previous=Battle.restore(old);
        if(previous==null) return;
        String key=slot(previous.stageIndex,previous.mode);
        if(!prefs.contains(key)) prefs.edit().putString(key,previous.checkpoint())
                .putLong(key+".time",System.currentTimeMillis()).remove("checkpoint").apply();
    }
    private Battle load(int index,Battle.Mode mode) {
        Battle b=Battle.restore(prefs.getString(slot(index,mode),null));
        return b!=null && b.stageIndex==index && b.mode==mode ? b : null;
    }
    private Battle recentSave() {
        Battle newest=null;
        long last=-1;
        for(Battle.Mode mode:Battle.Mode.values())for(int index=0;index<Battle.STAGES.length;index++) {
            long time=prefs.getLong(slot(index,mode)+".time",-1);
            if(time<=last || !playable(index,mode)) continue;
            Battle b=load(index,mode);
            if(b!=null) { last=time; newest=b; }
        }
        return newest;
    }
    Battle currentSave() { return load(chapter,mode); }
    boolean inProgress(int front,Battle.Mode kind) { return load(front,kind)!=null; }
    void selectFront(int index,Battle.Mode kind) {
        chapter=index; mode=playable(index,kind)?kind:Battle.Mode.CAMPAIGN;
        Battle record=currentSave();
        if(record!=null) adopt(record);
        else {
            heroType=validHero(prefs.getInt("commander",0));
            allyType=companion(prefs.getInt("companion",-1));
        }
    }
    private static int rewardFor(int front,Battle.Mode kind) {
        if(kind==Battle.Mode.CONVOY)return Battle.LOTUS;
        if(kind==Battle.Mode.NIGHT)return Battle.LANTERN;
        return kind==Battle.Mode.CAMPAIGN?front+2:-1;
    }
    boolean recruitVictory() {
        return sheet==Sheet.RESULT && battle!=null && battle.phase==Battle.Phase.WON &&
                joined==rewardFor(battle.stageIndex,battle.mode) && available(joined);
    }
    private int recruitFront() {
        if(!mode.sideStory())return Math.min(chapter+1,Battle.STAGES.length-1);
        int next=nextSide();
        return next<0?chapter:next/2;
    }
    private Battle.Mode recruitMode() {
        if(mode.sideStory()) {
            int next=nextSide();
            boolean night=next<0?mode==Battle.Mode.CONVOY:next%2==1;
            return night?Battle.Mode.NIGHT:Battle.Mode.CONVOY;
        }
        return recruitFront()==chapter?Battle.Mode.PINCER:Battle.Mode.CAMPAIGN;
    }
    boolean canLeadRecruit() {
        return recruitVictory() && playable(recruitFront(),recruitMode()) && !inProgress(recruitFront(),recruitMode());
    }
    void leadRecruit() {
        if(!canLeadRecruit())return;
        // Give the newcomer a first sortie without changing the player's preferred commander.
        int escort=battle.heroType;
        selectFront(recruitFront(),recruitMode());
        heroType=joined;
        allyType=companion(escort);
        begin(false);
    }
    void continueLatest() {
        if(saved!=null) { selectFront(saved.stageIndex,saved.mode); begin(true); }
        else showMission(nextMission());
    }
    void begin(boolean resume) {
        if(!playable(chapter,mode)) return;
        Battle checkpoint=currentSave();
        if(!available(heroType) || companion(allyType)!=allyType)return;
        if(resume && checkpoint!=null && !sameTeam(checkpoint)) {
            checkpoint=checkpoint.withCommanders(heroType,allyType);
            if(checkpoint==null) return;
        }
        if (!resume && checkpoint!=null
                && sheet!=Sheet.REPLACE && sheet!=Sheet.RESTART) {
            sheet=Sheet.REPLACE; rebuild(); return;
        }
        Battle lost=resume && checkpoint!=null && battle!=null && battle.phase==Battle.Phase.LOST &&
                battle.mode==checkpoint.mode && battle.stageIndex==checkpoint.stageIndex && battle.wave==checkpoint.wave+1?battle:null;
        battle = resume && checkpoint!=null ? checkpoint : new Battle(chapter,heroType,mode,allyType);
        battle.equip(preferredSignal());
        finishAt=0;
        joined=-1;
        newGuardian=false;
        finishedCollection=false;
        chapter=battle.stageIndex; adopt(battle);
        camera.reset();
        fast=prefs.getBoolean("fast",false);
        previousBreach=lost!=null && lost.mode.paired()?lost:null;
        savePrep(); go(Page.FIELD);
    }
    void pause() {
        if (sheet!=Sheet.NONE) return;
        if(battle!=null && (battle.phase==Battle.Phase.WON || battle.phase==Battle.Phase.LOST)) {
            resolve(); return;
        }
        selectedPad=-1; order=Order.NONE; sheet=Sheet.PAUSE; rebuild();
    }
    void browseEnemy(int kind) {
        if(sheet!=Sheet.NONE || asleep || (page!=Page.GUIDE && page!=Page.FIELD))return;
        bookFront=chapter;
        scoutReturn=page==Page.FIELD?kind:-1;
        bookEntry=kind==3 && mode==Battle.Mode.SIEGE?Battle.TROOP_TYPES:kind;
        sheet=Sheet.BESTIARY; rebuild();
    }
    void openOpening() {
        if(sheet!=Sheet.NONE || asleep || page!=Page.FIELD || battle==null || !battle.emptyOpening())return;
        selectedPad=-1; order=Order.NONE;
        useRecommended=true; sheet=Sheet.OPENING; rebuild();
    }
    void commitOpening(Battle origin,Battle staged) {
        if(sheet!=Sheet.OPENING || asleep || battle!=origin || !battle.emptyOpening() || staged==null)return;
        int cost=origin.gold-staged.gold;
        if(cost<=0 || !staged.canRearrange() || origin.mapIndex()!=staged.mapIndex())return;
        battle=staged;
        battle.shortcuts(lineup);
        savePrep(); cues.play(Cues.BUILD);
        unpause();
        hint("군량 "+cost+" 사용 · 첫 공세 전 회수 가능");
    }
    void openLineup() {
        if(sheet!=Sheet.NONE || asleep || (page!=Page.CAMPAIGN && page!=Page.FIELD))return;
        draft=new Battle.Lineup(lineup.code());
        trialType=lineup.slot(Battle.EMBER)<0?Battle.EMBER:lineup.get(0);
        trialStance=0;
        sheet=Sheet.LINEUP;
        rebuild();
    }
    void finishLineup(boolean keep) {
        if(sheet!=Sheet.LINEUP || draft==null)return;
        if(keep) {
            lineup=draft;
            prefs.edit().putString("lineup",lineup.code()).apply();
        }
        draft=null;
        unpause();
    }
    void openOfficers() {
        pendingLead=heroType; pendingAlly=allyType; editAlly=false;
        sheet=Sheet.HEROES; rebuild();
    }
    void openDrill(int hero) {
        if(sheet!=Sheet.HEROES || hero<0 || hero>=Battle.HERO_NAMES.length)return;
        drillType=hero; sheet=Sheet.DRILL; rebuild();
    }
    void chooseDrill() {
        if(sheet!=Sheet.DRILL || !available(drillType))return;
        sheet=Sheet.HEROES;
        chooseHero(drillType);
    }
    void chooseHero(int type) {
        if(!available(type))return;
        if(allyType<0) { pendingLead=type; applyOfficers(); return; }
        // A selected officer may switch posts. Changes stay tentative until Done.
        if(editAlly) {
            if(pendingLead==type)pendingLead=pendingAlly;
            pendingAlly=type;
        } else {
            if(pendingAlly==type)pendingAlly=pendingLead;
            pendingLead=type;
        }
        editAlly=!editAlly;
        rebuild();
    }
    void applyOfficers() {
        if(!available(pendingLead) || (mode.paired() &&
                (!available(pendingAlly) || pendingAlly==pendingLead)))return;
        if(page==Page.FIELD && (pendingLead!=heroType || pendingAlly!=allyType)) {
            if(battle==null) return;
            Battle changed=battle.withCommanders(pendingLead,pendingAlly);
            if(changed==null) return;
            battle=changed;
            savePrep();
        }
        heroType=pendingLead; allyType=pendingAlly;
        SharedPreferences.Editor edit=prefs.edit().putInt("commander",heroType);
        if(allyType>=0)edit.putInt("companion",allyType);
        edit.apply();
        unpause();
        if(page==Page.FIELD)hint(Battle.HERO_NAMES[heroType]+"  ·  "+
                (allyType<0?Battle.HERO_SKILL[heroType]:Battle.HERO_NAMES[allyType]+" 출전"));
    }
    void unpause() { sheet=Sheet.NONE; rebuild(); }
    void leaveField() {
        if(battle!=null && battle.phase==Battle.Phase.PREP) savePrep();
        battle=null; go(Page.CAMPAIGN);
    }
    void savePrep() {
        if(battle==null) return;
        String record=battle.checkpoint(); if(record==null) return;
        String key=slot(battle.stageIndex,battle.mode);
        prefs.edit().putString(key,record).putLong(key+".time",System.currentTimeMillis()).apply();
        saved=Battle.restore(record);
    }
    void resolve() {
        if (sheet==Sheet.RESULT || battle==null) return;
        boolean won=battle.phase==Battle.Phase.WON;
        if(!won && battle.phase!=Battle.Phase.LOST) return;
        finishedCollection=false;
        if(won) {
            newGuardian=battle.earnedGuardian() && !guardian(chapter);
            boolean wasComplete=allHonors();
            int recruit=rewardFor(chapter,mode);
            joined=recruit>=0 && !available(recruit)?recruit:-1;
            String key=slot(chapter,mode);
            SharedPreferences.Editor edit=prefs.edit().remove(key).remove(key+".time");
            if(newGuardian)edit.putBoolean("guardian."+chapter,true);
            if(mode.sideStory()) {
                int score=battle.wagon==null?battle.lives:battle.wagon.delivered;
                edit.putInt(mode.key+"best."+chapter,Math.max(sideBest(chapter,mode),score));
            } else if(mode==Battle.Mode.SHOWDOWN) edit.putBoolean("seal."+chapter,true);
            else if(mode==Battle.Mode.SIEGE) edit.putInt("siege."+chapter,Math.max(siegeBest(chapter),battle.lives));
            else if(mode==Battle.Mode.PINCER) edit.putInt("twin."+chapter,Math.max(defended(chapter),battle.lives));
            else edit.putInt("stars."+chapter,Math.max(stars(chapter),battle.stars()));
            edit.apply(); saved=recentSave();
            finishedCollection=!wasComplete && allHonors();
        }
        // The reward is durable before the last hit fades, even if Android backgrounds the app.
        finishAt=asleep?0:android.os.SystemClock.uptimeMillis()+510;
        selectedPad=-1; order=Order.NONE; sheet=Sheet.RESULT;
        cues.play(won?Cues.WIN:Cues.LOSS); rebuild();
    }
    void hint(String text) { notice=text; noticeUntil=android.os.SystemClock.uptimeMillis()+2800; hud.sync(true); }
    boolean back() {
        if(page==Page.FIELD && hud.board==null) { leaveField(); return true; }
        if(sheet==Sheet.DRILL) { sheet=Sheet.HEROES;rebuild();return true; }
        if(sheet==Sheet.LINEUP) { finishLineup(false);return true; }
        if(sheet==Sheet.BESTIARY) {
            unpause();
            if(page==Page.FIELD && scoutReturn>=0)hud.restoreScout(scoutReturn);
            return true;
        }
        if (sheet==Sheet.SOUND) {
            cues.saveLevels();
            sheet=page==Page.FIELD?Sheet.PAUSE:Sheet.NONE;
            rebuild(); return true;
        }
        if (sheet==Sheet.RESULT) { leaveField(); return true; }
        if (sheet==Sheet.RESTART) { sheet=battle.phase==Battle.Phase.LOST?Sheet.RESULT:Sheet.PAUSE; rebuild(); return true; }
        if (sheet==Sheet.HEROES && page==Page.FIELD) { sheet=Sheet.PAUSE; rebuild(); return true; }
        if (sheet==Sheet.REPLACE || sheet==Sheet.PAUSE || sheet==Sheet.HEROES || sheet==Sheet.SIGNALS ||
                sheet==Sheet.OPENING) { unpause(); return true; }
        switch(page) {
            case TITLE: return false;
            case CAMPAIGN: go(Page.TITLE); break;
            case FINALE: go(ending==Ending.STARS?Page.GUARDIANS:Page.RECORDS); break;
            case GUARDIANS: go(Page.CAMPAIGN); break;
            case RECORDS: go(Page.CAMPAIGN); break;
            case GUIDE:
                if(guidePage>=0) { guidePage=-1; rebuild(); }
                else closeGuide();
                break;
            case FIELD:
                if(selectedPad!=-1 || order!=Order.NONE || hud.scouting()) { hud.clearCommand(); break; }
                pause(); break;
        }
        return true;
    }
}
