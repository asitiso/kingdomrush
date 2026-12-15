package kr.sanseong.game;

import android.os.SystemClock;
import android.util.Log;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import java.lang.reflect.Field;

/** Compiled exclusively in the isolated QA application. Real input, frame callbacks, saves and redraws.
 * Fast-forward only the spawned/enemy counters so a wave ends with the finger still down. */
final class TransitionProbe {
    private static final int CASES=6;
    private final CommandScreen s;
    private int run, previews;
    private long downAt,deadline;
    private int startX,startY;
    private int fingerX,fingerY;
    private boolean terminal;
    private long beforeField;

    TransitionProbe(CommandScreen s) {
        this.s=s;
        // Fail if the first Android frame contains only the window background.
        s.getViewTreeObserver().addOnDrawListener(new android.view.ViewTreeObserver.OnDrawListener() {
            @Override public void onDraw() {
                expect(s.getChildCount()>0 && s.safe.getChildCount()>0,"empty first frame");
                s.post(()->s.getViewTreeObserver().removeOnDrawListener(this));
            }
        });
    }
    private static void expect(boolean ok,String message) {
        if(!ok)throw new AssertionError(message);
    }
    private static Field member(Object object,String name) {
        try {
            Field f=object.getClass().getDeclaredField(name); f.setAccessible(true); return f;
        } catch(Exception ex) {throw new AssertionError(ex);}
    }
    private static Object get(Object object,String name) {
        try {return member(object,name).get(object);}catch(Exception ex){throw new AssertionError(ex);}
    }
    private Button march() { return (Button)get(s.hud,"marchButton"); }
    private Button command() { return ((Button[])get(s.hud,"choices"))[run%2==0?1:3]; }
    void enterMap() {
        expect("kr.sanseong.qa.flow".equals(s.host.getPackageName()),"isolated loader probe");
        s.prefs.edit().clear().putInt("stars.0",3).apply();
        s.saved=null;
        s.selectFront(1,Battle.Mode.CAMPAIGN);
        s.go(CommandScreen.Page.CAMPAIGN);
        s.begin(false);
        expect(s.hud.board==null && s.painter==null,"departure must yield the UI thread");
        expect(s.back() && s.page==CommandScreen.Page.CAMPAIGN,"back while a map is being painted");
        s.selectFront(0,Battle.Mode.CAMPAIGN);
        s.go(CommandScreen.Page.CAMPAIGN);
        // Leave before the first map is fully painted. Switching campaigns must never
        // reuse the previous campaign's terrain or interpret an old DOWN in the new HUD.
        beforeField=SystemClock.uptimeMillis();
        s.postOnAnimation(()->s.postOnAnimation(this::begin));
    }
    private void afterArrival(Runnable action) {
        long limit=SystemClock.uptimeMillis()+10000;
        s.postOnAnimation(new Runnable() {
            private View lastBoard;
            @Override public void run() {
                expect(s.page==CommandScreen.Page.FIELD && s.battle!=null,"left field while arriving");
                expect(s.battle.wave==0 && s.battle.phase==Battle.Phase.PREP,"advance while arriving");
                // Insets can replace the entire field between the layout pass and the
                // next frame. Only send input to a measured button on the same board.
                WarBoard board=s.hud.board;
                if(board==null || board!=lastBoard || !board.isLaidOut() ||
                        !choice(0).isLaidOut() || !march().isLaidOut()) {
                    expect(SystemClock.uptimeMillis()<limit,"timed out laying out "+s.battle.mapIndex());
                    lastBoard=board;
                    s.postOnAnimation(this);
                    return;
                }
                expect(s.painter!=null && s.painter.prepared(s.battle.mapIndex()),"stale map");
                expect(choice(0).isShown() && choice(0).getWidth()>0 && choice(0).getHeight()>0,"missing portrait "+run);
                action.run();
            }
        });
    }
    void begin() {
        if(run==CASES*Battle.Mode.values().length*Battle.STAGES.length) {
            verifyCampaign(0); return;
        }
        s.mode=Battle.Mode.values()[run/CASES/Battle.STAGES.length];
        s.chapter=run/CASES%Battle.STAGES.length;
        s.battle=new Battle(s.chapter,1,s.mode);
        s.heroType=1; s.allyType=s.battle.ally==null?-1:s.battle.ally.type;
        terminal=s.battle.totalWaves==1;
        s.fast=(run/2)%2==0;
        s.go(CommandScreen.Page.FIELD);
        if(run==CASES) {
            expect(s.hud.board==null,"second map should prepare outside the frame");
            s.suspendGame();
            expect(s.sheet==CommandScreen.Sheet.PAUSE && s.asleep,"background while loading");
            s.wake();
            afterArrival(()->{
                expect(s.sheet==CommandScreen.Sheet.PAUSE,"arrival should retain pause state");
                s.unpause(); afterArrival(this::startWave);
            });
        } else afterArrival(this::startWave);
    }
    // Seed only this probe's private storage. The tested app's saves are never opened.
    private void verifyCampaign(int front) {
        if(front==0) {
            expect("kr.sanseong.qa.flow".equals(s.host.getPackageName()),"requires QA package");
            s.prefs.edit().clear().putInt("commander",0).apply();
            s.saved=null;
            s.continueLatest();
            expect(s.page==CommandScreen.Page.CAMPAIGN && s.chapter==0,"first mission");
            s.begin(false);
        }
        afterArrival(()->verifyVictory(front));
    }
    private void verifyVictory(int front) {
        expect(s.battle.stageIndex==front && !s.storyComplete(),"premature finale");
        s.finale(CommandScreen.Ending.STANDARD);
        expect(s.page==CommandScreen.Page.FIELD,"locked finale");
        int previous=s.battle.heroType;
        s.battle.phase=Battle.Phase.WON;
        s.battle.lives=11;
        s.battle.wave=s.battle.totalWaves;
        s.resolve();
        expect(s.nextMission()==front+1 && s.joined==front+2 && s.canLeadRecruit(),"new recruit "+front);
        expect(s.earned(CommandScreen.Ending.STANDARD)==(front==3),"story award "+front);
        s.leadRecruit();
        expect(s.page==CommandScreen.Page.FIELD && s.sheet==CommandScreen.Sheet.NONE &&
               s.battle.heroType==front+2 && s.prefs.getInt("commander",-1)==0,"recruit preference "+front);
        expect(s.saved!=null && s.saved.heroType==front+2,"recruit save "+front);
        if(front<3) {
            s.postOnAnimation(()->verifyCampaign(front+1));return;
        }
        expect(s.battle.mode==Battle.Mode.PINCER && s.battle.ally.type==previous,"last recruit escort");
        afterArrival(this::verifyStory);
    }
    private void verifyStory() {
        s.go(CommandScreen.Page.TITLE);
        s.continueLatest();
        expect(s.page==CommandScreen.Page.FIELD && s.mode==Battle.Mode.PINCER && s.heroType==5,"prioritize checkpoint");
        s.finale(CommandScreen.Ending.STANDARD);
        expect(s.page==CommandScreen.Page.FINALE && s.battle==null,"story scene");
        s.showMission(s.nextMission());
        expect(s.chapter==0 && s.mode==Battle.Mode.SHOWDOWN && s.inProgress(3,Battle.Mode.PINCER),"next mission");
        s.postOnAnimation(this::verifySuggestions);
    }
    private void verifySuggestions() {
        int fronts=Battle.STAGES.length;
        for(Battle.Mode kind:Battle.Mode.values())if(kind!=Battle.Mode.CAMPAIGN) {
            for(int i=0;i<fronts;i++) {
                expect(s.nextMission()==kind.ordinal()*fronts+i && s.playable(i,kind),"next "+kind+" "+i);
                switch(kind) {
                    case SHOWDOWN: s.prefs.edit().putBoolean("seal."+i,true).apply();break;
                    case PINCER: s.prefs.edit().putInt("twin."+i,1).apply();break;
                    case SIEGE: s.prefs.edit().putInt("siege."+i,1).apply();break;
                    default: s.prefs.edit().putInt(kind.key+"best."+i,1).apply();
                }
            }
        }
        expect(s.nextMission()==-1,"all defended");
        expect(s.available(Battle.LOTUS) && s.available(Battle.LANTERN),"recognize earlier side victories");
        s.showMission(s.nextMission());
        expect(s.page==CommandScreen.Page.RECORDS,"completed route");
        s.prefs.edit().putInt("stars.1",0).apply();
        expect(!s.earned(CommandScreen.Ending.STANDARD) && s.nextMission()==1,"missing front");
        s.showMission(0);
        s.begin(false);
        expect(s.battle!=null && s.page==CommandScreen.Page.FIELD && !s.available(3),"drill setup");
        Battle live=s.battle;
        String saved=live.checkpoint();
        expect(saved.equals(s.currentSave().checkpoint()),"missing initial formation");
        afterArrival(()->{
            // Preparation advances its clock between saving the formation and opening the roster.
            // Preserve two distinct snapshots so that writes in either direction fail this test.
            live.update(.1f);
            String record=live.checkpoint();
            expect(!record.equals(saved) && live.time>0,"drill needs a running preparation clock");
            expect(saved.equals(s.currentSave().checkpoint()),"arrival changed the save");
            s.openOfficers();
            verifyDrill(0,live,record,saved);
        });
    }
    private void verifySideRewards() {
        expect("kr.sanseong.qa.flow".equals(s.host.getPackageName()),"requires isolated QA package");
        s.prefs.edit().clear().putInt("commander",0).putInt("stars.0",1).apply();
        s.saved=null;
        expect(!s.available(Battle.LOTUS) && !s.available(Battle.LANTERN),"both newcomers initially locked");
        s.selectFront(0,Battle.Mode.CONVOY);
        s.go(CommandScreen.Page.CAMPAIGN);
        s.begin(false);
        afterArrival(()->{
            s.battle.wagon.delivered=1;
            s.battle.wave=s.battle.totalWaves;
            s.battle.phase=Battle.Phase.WON;
            s.resolve();
            expect(s.joined==Battle.LOTUS && s.recruitVictory() && s.canLeadRecruit() &&
                    !s.available(Battle.LANTERN),"first convoy grants only the healer");
            s.leadRecruit();
            afterArrival(()->{
                expect(s.mode==Battle.Mode.NIGHT && s.heroType==Battle.LOTUS && s.allyType==0,
                        "take healer and previous commander to the night map");
                s.battle.wave=s.battle.totalWaves;
                s.battle.phase=Battle.Phase.WON;
                s.resolve();
                expect(s.joined==Battle.LANTERN && s.canLeadRecruit(),"night reward");
                s.leadRecruit();
                afterArrival(()->{
                    expect(s.mode==Battle.Mode.CONVOY && s.heroType==Battle.LANTERN && s.allyType==-1 &&
                            s.prefs.getInt("commander",-1)==0,"newcomer preserves chosen commander");
                    s.battle.wagon.delivered=9;
                    s.battle.wave=s.battle.totalWaves;
                    s.battle.phase=Battle.Phase.WON;
                    s.resolve();
                    expect(!s.recruitVictory() && !s.canLeadRecruit() && s.joined==-1,"no duplicate recruit");
                    Log.i("SanseongFlow","PASS "+run+" transitions, 24 opening plans and scout returns, recruitment, plot previews, focus and drills");
                });
            });
        });
    }
    private void verifyDrill(int type,Battle live,String record,String saved) {
        expect(s.sheet==CommandScreen.Sheet.HEROES && s.battle==live,"drill replaced live field "+type);
        expect(record.equals(live.checkpoint()),"drill touched live formation "+type);
        expect(saved.equals(s.currentSave().checkpoint()),"drill changed saved formation "+type);
        if(type==Battle.HERO_NAMES.length) {
            expect(previews==192,"all plot previews");
            verifySideRewards();
            return;
        }
        s.openDrill(type);
        s.postOnAnimation(()->s.postOnAnimation(()->{
            expect(s.sheet==CommandScreen.Sheet.DRILL && record.equals(live.checkpoint()),"drill "+type);
            expect(saved.equals(s.currentSave().checkpoint()),"drill wrote during preview "+type);
            if(type==3) {
                s.chooseDrill();
                expect(s.sheet==CommandScreen.Sheet.DRILL,"selected a locked officer");
            }
            s.back();
            verifyDrill(type+1,live,record,saved);
        }));
    }
    // Derive expected centres only from the layout, independently of the drag listener.
    private int[] centre(View control) {
        int x=control.getWidth()/2,y=control.getHeight()/2;
        for(View v=control;v!=s;v=(View)v.getParent()) {
            x+=v.getLeft(); y+=v.getTop();
        }
        return new int[]{x,y};
    }
    private void dragOfficer() {
        Button lead=((Button[])get(s.hud,"choices"))[0];
        int[] start=centre(lead);
        int[] point=centre(s.hud.board);
        int x=point[0],y=point[1];
        float wx=s.camera.worldX(s.hud.board.getWidth()*.5f),wy=s.camera.worldY(s.hud.board.getHeight()*.5f);
        float[] expected=new float[2];
        s.battle.resolvePost(s.battle.hero,wx,wy,expected);
        send(MotionEvent.ACTION_DOWN,start[0],start[1]);
        send(MotionEvent.ACTION_MOVE,x,y);
        send(MotionEvent.ACTION_UP,x,y);
        expect(s.order==CommandScreen.Order.NONE && Math.hypot(s.battle.hero.targetX-expected[0],
                s.battle.hero.targetY-expected[1])<1.5,"portrait drop missed "+run);
    }
    private void startWave() {
        if(run==0) {
            int[] button=centre(march());
            int x=button[0],y=button[1];
            MotionEvent stale=MotionEvent.obtain(beforeField,beforeField,MotionEvent.ACTION_DOWN,x,y,0);
            try {
                expect(s.dispatchTouchEvent(stale) && !march().isPressed(),"old touch reached new controls");
            } finally {stale.recycle();}
            send(MotionEvent.ACTION_UP,x,y);
            expect(s.battle.phase==Battle.Phase.PREP,"queued tap started a wave");
        }
        expect((Integer)get(s.painter,"activeChapter")==s.battle.mapIndex(),"stale terrain "+run);
        expect(get(s.hud,"earned")==null,"carried over grain "+run);
        if(run%CASES==0) {
            verifyOpening();
            return;
        }
        launchWave();
    }
    private Button control(View view,String description) {
        CharSequence label=view.getContentDescription();
        if(view instanceof Button && view.isShown() && label!=null &&
                label.toString().startsWith(description))return (Button)view;
        if(view instanceof ViewGroup) {
            ViewGroup group=(ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++) {
                Button button=control(group.getChildAt(i),description);
                if(button!=null)return button;
            }
        }
        return null;
    }
    private void verifyOpening() {
        Battle origin=s.battle;
        String checkpoint=origin.checkpoint();
        String lineup=s.lineup.code();
        int kind=0;
        while(kind<Battle.TROOP_TYPES && origin.nextRoadKind(0,kind)+origin.nextRoadKind(1,kind)==0)kind++;
        expect(kind<Battle.TROOP_TYPES,"forecast has an enemy "+run);
        s.hud.restoreScout(kind);
        expect((Integer)get(s.hud,"inspecting")==kind,"scout did not select enemy "+run);
        s.browseEnemy(kind);
        expect(s.sheet==CommandScreen.Sheet.BESTIARY,"scout did not open bestiary "+run);
        expect(s.back() && (Integer)get(s.hud,"inspecting")==kind &&
                checkpoint.equals(origin.checkpoint()),"bestiary return changed the field "+run);
        Button deploy=(Button)get(s.hud,"deploy");
        expect(deploy.performClick() && s.sheet==CommandScreen.Sheet.OPENING,"scout opening entry "+run);
        expect(s.back() && s.battle==origin && checkpoint.equals(origin.checkpoint()),"opening cancel spent grain "+run);
        s.openOpening();
        Button confirm=control(s.safe,"첫 배치 확정, 군량 ");
        expect(confirm!=null && confirm.isEnabled() && confirm.performClick(),"opening confirmation "+run);
        expect(s.battle!=origin && s.battle.gold<origin.gold && s.battle.wave==0 &&
                lineup.equals(s.lineup.code()) && s.saved!=null &&
                s.saved.checkpoint().equals(s.battle.checkpoint()),"opening did not save the preview "+run);
        s.battle=origin;
        s.go(CommandScreen.Page.FIELD);
        s.savePrep();
        afterArrival(()->{
            dragOfficer();
            comparePlots();
        });
    }
    private void launchWave() {
        expect(march().performClick() && s.battle.phase==Battle.Phase.WAVE,"wave button");
        s.postOnAnimation(()->s.postOnAnimation(this::hold));
    }
    private Button choice(int i) { return ((Button[])get(s.hud,"choices"))[i]; }
    private void comparePlots() {
        int kind=(run/CASES)%Battle.TOWER_NAMES.length, initial=s.battle.gold;
        s.hud.selectPad(3);
        int edit=Battle.TOWER_NAMES.length+1;
        expect(choice(edit).performClick() && s.sheet==CommandScreen.Sheet.LINEUP,"editor entry "+run);
        String code=s.lineup.code();
        s.draft.put(0,kind);
        expect(s.back() && code.equals(s.lineup.code()) && s.selectedPad==3,"cancel edit "+run);
        expect(choice(edit).performClick(),"reopen editor "+run);
        s.draft.put(0,kind);
        s.finishLineup(true);
        expect(s.sheet==CommandScreen.Sheet.NONE && s.lineup.get(0)==kind &&
                s.lineup.code().equals(s.prefs.getString("lineup","")) && s.selectedPad==3,"commit "+run);
        int count=0;
        for(int i=0;i<Battle.TOWER_NAMES.length;i++)if(choice(i)!=null)count++;
        expect(count==Battle.QUICK_COUNT && choice(kind)!=null && s.battle.gold==initial,"five slots "+run);
        expect(choice(kind).performLongClick(),"hold build "+run);
        s.postOnAnimation(()->s.postOnAnimation(()->verifyComparison(kind,initial)));
    }
    private void verifyComparison(int kind,int initial) {
        int origin=s.selectedPad;
        expect(s.hud.previewTower()==kind && s.battle.gold==initial && s.battle.towers[origin]==null,
                "preview should be free "+run);
        View menu=(View)get(s.hud,"siteMenu");
        expect(menu.getWidth()>0 && menu.getX()>=0 && menu.getY()>=0 &&
               menu.getX()+menu.getWidth()<=s.hud.board.getWidth() &&
               menu.getY()+menu.getHeight()<=s.hud.board.getHeight(),"preview offscreen "+run);
        // Every alternative plot must still accept a tap at its centre in the overview.
        for(float[] p:s.battle.stage.pads) {
            int x=s.hud.board.screenX(p[0]),y=s.hud.board.screenY(p[1]);
            expect(x<menu.getX() || x>=menu.getX()+menu.getWidth() ||
                   y<menu.getY() || y>=menu.getY()+menu.getHeight(),"preview covers a plot "+run+" at "+x+","+y);
        }
        int[] center=centre(s.hud.board);
        // Starting at 3, visit 4,5,6,7,0,1,2, then finish on 1 for the purchase.
        previews++;
        int index=origin==2?1:(origin+1)%s.battle.stage.pads.length;
        float[] dest=s.battle.stage.pads[index];
        int tx=center[0]-s.hud.board.getWidth()/2+s.hud.board.screenX(dest[0]);
        int ty=center[1]-s.hud.board.getHeight()/2+s.hud.board.screenY(dest[1]);
        send(MotionEvent.ACTION_DOWN,tx,ty);send(MotionEvent.ACTION_UP,tx,ty);
        expect(s.selectedPad==index && s.hud.previewTower()==kind && s.battle.gold==initial,
                "comparison moved or lost "+run+" from "+origin+" to "+index+" got "+s.selectedPad);
        if(origin!=2) {
            s.postOnAnimation(()->s.postOnAnimation(()->verifyComparison(kind,initial)));
            return;
        }
        expect(choice(0).performClick() && s.battle.towers[1]!=null && s.battle.towers[1].type==kind &&
               s.battle.gold==initial-Battle.BUILD_COST[kind] && s.hud.previewTower()<0,"one purchase "+run);
        s.hud.selectPad(1);
        expect(choice(1).performClick() && s.battle.towers[1]==null && s.battle.gold==initial,"restore budget "+run);
        s.hud.clearCommand();
        s.postOnAnimation(this::launchWave);
    }
    private void send(int action,int x,int y) {
        long now=SystemClock.uptimeMillis();
        if(action==MotionEvent.ACTION_DOWN)downAt=now;
        MotionEvent event=MotionEvent.obtain(downAt,now,action,x,y,0);
        try {
            boolean handled=s.dispatchTouchEvent(event);
            if(action==MotionEvent.ACTION_DOWN)expect(handled,"unhandled touch at "+x+","+y);
        } finally { event.recycle(); }
    }
    private void checkFocus() {
        // Keep the clock stationary for these DOWN/UP races. Move two actual enemy objects
        // between input events without ever writing a synthetic formation to a checkpoint.
        Battle b=s.battle;
        int[] center=centre(s.hud.board);
        int x=center[0]-s.dp(76),y=center[1];
        float wx=s.camera.worldX(s.hud.board.getWidth()/2-s.dp(76)),wy=s.camera.worldY(s.hud.board.getHeight()/2);
        Battle.Enemy first=new Battle.Enemy(0,200,50,0,b.stage);
        Battle.Enemy next=new Battle.Enemy(1,201,50,0,b.stage);
        first.x=wx;first.y=wy+17;
        next.x=wx+74;next.y=wy+17;
        b.enemies.add(first);b.enemies.add(next);
        send(MotionEvent.ACTION_DOWN,x,y);first.x+=85;next.x=wx;
        send(MotionEvent.ACTION_UP,x,y);
        expect(b.focused()==first,"tap must follow the original enemy "+run);
        send(MotionEvent.ACTION_DOWN,x,y);send(MotionEvent.ACTION_UP,x,y);
        expect(b.focused()==next,"retarget "+run);
        send(MotionEvent.ACTION_DOWN,x,y);send(MotionEvent.ACTION_UP,x,y);
        expect(b.focused()==null,"toggle focus "+run);
        send(MotionEvent.ACTION_DOWN,x,y);next.hp=0;first.x=wx;
        send(MotionEvent.ACTION_UP,x,y);
        expect(b.focused()==null && s.selectedPad<0,"fallen enemy selected "+run);
        send(MotionEvent.ACTION_DOWN,x,y);send(MotionEvent.ACTION_CANCEL,x,y);
        expect(b.focused()==null,"cancel designated a unit "+run);
        send(MotionEvent.ACTION_DOWN,x,y);
        send(MotionEvent.ACTION_MOVE,x+s.dp(36),y);
        send(MotionEvent.ACTION_UP,x+s.dp(36),y);
        expect(b.focused()==null && s.order==CommandScreen.Order.NONE,"drag targeted an enemy "+run);
        s.camera.reset();s.hud.board.cameraChanged();
        if(b.showdown) {
            Battle.Enemy chief=new Battle.Enemy(3,202,350,0,b.stage);
            b.enemies.add(chief);
            s.hud.sync(true);
            View banner=(View)get(s.hud,"bossBanner");
            expect(banner.isShown() && banner.performLongClick() && b.focused()==chief,"boss focus "+run);
            expect(((Button)get(s.hud,"focusButton")).performClick() && b.focused()==null,"release focus "+run);
            b.enemies.remove(chief);
        }
        b.enemies.remove(first);b.enemies.remove(next);
        s.hud.sync(true);
    }
    private void hold() {
        if(run%CASES==0)checkFocus();
        Button c=command();
        expect(c.isShown() && c.isEnabled() && c.getWidth()>0,"order button");
        int[] pos=centre(c);
        startX=pos[0]; startY=pos[1];
        fingerX=s.getWidth()/2; fingerY=s.getHeight()/2;
        int variant=(run%CASES)/2;
        if(variant==0) {
            // Select first, then press and hold the map.
            c.performClick();
            send(MotionEvent.ACTION_DOWN,fingerX,fingerY);
        } else {
            send(MotionEvent.ACTION_DOWN,startX,startY);
            if(variant==1)send(MotionEvent.ACTION_MOVE,fingerX,fingerY);
        }
        if(variant!=2)expect(s.order==(run%2==0?CommandScreen.Order.SIGNAL:CommandScreen.Order.GUARD),"unarmed "+run);
        else {fingerX=startX; fingerY=startY;}
        Battle b=s.battle;
        // Preserve the normal save validator's kills + breaches == total invariant.
        b.kills=(Integer)get(b,"waveSize");
        try {member(b,"spawned").setInt(b,b.kills);}
        catch(Exception ex) {throw new AssertionError(ex);}
        b.enemies.clear();
        deadline=SystemClock.uptimeMillis()+3500;
        s.postOnAnimation(this::verify);
    }
    private void verify() {
        if(s.battle.phase==Battle.Phase.WAVE || terminal && s.sheet!=CommandScreen.Sheet.RESULT) {
            expect(SystemClock.uptimeMillis()<deadline,"stalled "+run);
            s.postOnAnimation(this::verify); return;
        }
        send(MotionEvent.ACTION_UP,fingerX,fingerY);
        expect(s.order==CommandScreen.Order.NONE && s.selectedPad<0,"stale input "+run);
        if(terminal) {
            expect(s.battle.phase==Battle.Phase.WON && s.sheet==CommandScreen.Sheet.RESULT,"lost result");
        } else {
            expect(s.battle.phase==Battle.Phase.PREP && s.sheet==CommandScreen.Sheet.NONE,"missing prep");
            expect((Integer)get(s.hud,"payout")>=18,"missing grain bonus "+run);
            expect(s.hud.board.signalCount()<0 && march().isShown() && march().isEnabled() &&
                   command().isAttachedToWindow() && !command().isEnabled(),"stale commands "+run);
            expect(s.saved!=null && s.saved.wave==1 && s.saved.stageIndex==s.chapter && s.saved.mode==s.mode,
                   "missing checkpoint "+run);
        }
        run++;
        if(run%CASES==0)Log.i("SanseongFlow","cases "+run);
        s.postOnAnimation(this::begin);
    }
}
