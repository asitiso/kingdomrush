package kr.sanseong.game;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

/** Host-side tests of the same model packaged into the APK. Run with -ea or without it. */
public final class BattleTest {
    private static final float FRAME = 1f / 60f;
    private static int checks;

    private static void check(boolean ok, String label) {
        checks++;
        if (!ok) throw new AssertionError(label);
    }

    private static void tick(Battle battle, float seconds) {
        for (int i = 0; i < Math.round(seconds / FRAME); i++) battle.update(FRAME);
    }

    private static void testDrill() {
        for(int i=0;i<Battle.HERO_NAMES.length;i++) {
            Battle scene=Battle.demonstration(i);
            check(scene.checkpoint()==null && scene.hero.hits==3 && scene.phase==Battle.Phase.WAVE,"detached drill "+i);
            tick(scene,.56f);
            check(scene.hero.hits==0 && !scene.effects.isEmpty(),"fourth hit in drill "+i);
            if(i==Battle.FALCON)check(scene.boss()!=null && scene.boss().marked>0,"prefer boss in rehearsal");
            else if(i==Battle.DRUMMER)check(scene.inspired(scene.towers[0].x,scene.towers[0].y),"rally drill");
            else for(Battle.Enemy enemy:scene.enemies) {
                check(enemy.hp<enemy.maxHp,"drill hits all three "+i);
                if(i==Battle.FROST)check(enemy.slow>0,"all slowed");
            }
            tick(scene,1.55f);
            check(scene.enemies.size()==3 && scene.kills==0 && scene.gainedGrain()==0,"formation still intact "+i);
            if(i==Battle.WARDEN)check(scene.enemies.get(0).x>148,"shield push visible");
        }
    }
    private static void testSideHeroes() {
        Battle bloom=Battle.demonstration(Battle.LOTUS);
        Battle.Guard hurt=bloom.guards.get(0),full=new Battle.Guard(72,75,72,75),
                far=new Battle.Guard(380,75,380,75),fallen=new Battle.Guard(74,75,74,75);
        full.life=16; far.life=6; fallen.life=0;
        bloom.guards.add(full);bloom.guards.add(far);bloom.guards.add(fallen);
        tick(bloom,.52f);
        check(hurt.life>6 && hurt.life<7 && full.life<=full.maxLife() && full.life>16.8f,"heal capped at max");
        check(far.life<6 && fallen.life<=0 && !bloom.guards.contains(fallen),"no resurrection or remote heal");
        check(hasEffect(bloom,Battle.Effect.MEND),"healing sign");
        Battle mask=Battle.demonstration(Battle.LANTERN);
        Battle.Enemy standard=mask.enemies.get(0);
        Battle.Enemy chief=new Battle.Enemy(3,11,120,0,standard.road);
        chief.progress=133;chief.wards=3;mask.enemies.add(chief);
        tick(mask,.18f);
        check(mask.standardRaised(standard) && mask.enemies.get(1).sheltered,"aura before seal");
        tick(mask,.36f);
        check(standard.muted>1.8f && chief.muted>.8f && chief.muted<=1,"shorter boss seal");
        check(!mask.standardRaised(standard) && !mask.enemies.get(1).sheltered,"suppressed aura");
        check(chief.hp==106 && chief.wards==2,"seal pierces a ward at contact");
        tick(mask,1.01f);
        check(chief.muted==0 && standard.muted>0,"boss recovers first");
        tick(mask,1);
        check(mask.standardRaised(standard) && mask.enemies.get(1).sheltered,"aura resumes");
        Battle ridge=lordProbe(1);
        Battle.Enemy cat=ridge.boss();cat.age=0;cat.muted=.12f;
        check(!ridge.charging(cat) && !ridge.counterWindow(cat),"silence interrupts charge");
        tick(ridge,.2f);check(ridge.charging(cat),"charge after silence");
        Battle river=lordProbe(2);
        Battle.Enemy sage=river.boss(),near=extra(river,0,0);
        sage.healing=.001f;sage.muted=.16f;near.hp=70;
        tick(river,.12f);
        check(near.hp==70 && !river.counterWindow(sage),"no heal or redundant order in seal");
        tick(river,.12f);check(near.hp==84,"delayed healing returns");
        Battle march=new Battle(2);
        march.startWave();
        Battle.Enemy drum=extra(march,3,0),escort=extra(march,0,0);
        drum.muted=.15f;tick(march,.08f);check(!escort.hastened,"silenced drummer");
        tick(march,.12f);check(escort.hastened,"drummer resumes");
    }

    private static void testBudgetIndicators() {
        Battle b=new Battle(0);
        int minimum=Arrays.stream(Battle.BUILD_COST).min().getAsInt();
        b.gold=minimum-1;
        check(!b.canAffordSite() && !b.upgradeReady(0),"construction still too expensive");
        b.gold=minimum;
        check(b.canAffordSite() && !b.upgradeReady(0),"cheapest building becomes available");
        for(int kind=0;kind<Battle.BUILD_COST.length;kind++) {
            b=new Battle(0);
            b.gold=Battle.BUILD_COST[kind];
            check(b.build(0,kind) && !b.canAffordSite(),"depleted after purchase");
            for(int step=1;step<Battle.MAX_LEVEL;step++) {
                b.gold=b.upgradeCost(0)-1;
                check(!b.upgradeReady(0) && !b.upgrade(0),"one grain short");
                b.gold++;
                check(b.upgradeReady(0) && b.upgrade(0) && !b.upgradeReady(0),"spend exact balance");
            }
            b.gold=1000;
            check(!b.upgradeReady(0) && !b.upgradeReady(-1) && !b.upgradeReady(b.towers.length),
                    "no promotion for maximum rank or invalid plot");
            check(b.build(1,kind) && b.startWave() && b.upgradeReady(1),"promotion in wave");
            b.phase=Battle.Phase.WON;
            check(!b.canAffordSite() && !b.upgradeReady(1),"no prompts over results");
        }
    }
    private static void testGrainReceipts() {
        Battle b=new Battle(0);
        check(b.gainedGrain()==0 && b.build(0,0) && b.sell(0) && b.gainedGrain()==0,
                "refund is not earned grain");
        int initial=b.gold;
        check(b.startWave(),"wave for beacon receipt");
        Battle.Enemy a=new Battle.Enemy(0,1,10,30,b.stage);
        Battle.Enemy h=new Battle.Enemy(2,2,10,30,b.stage);
        a.x=h.x=350; a.y=h.y=200;
        b.enemies.add(a); b.enemies.add(h);
        check(b.cast(350,200) && b.gainedGrain()==12 && b.gold==initial+12,
                "beacon kills credit both rewards before another simulation step");
        check(b.build(2,1) && b.sell(2) && b.gainedGrain()==12,"in-wave sale leaves earnings unchanged");
        Battle fire=new Battle(3);
        check(fire.startWave(),"wave for support receipt");
        Battle.Enemy e=new Battle.Enemy(Battle.VANGUARD,0,4,30,fire.stage);
        fire.enemies.add(e);
        check(fire.callAid() && fire.gainedGrain()==7,"instant fire reward");
        Battle convoy=new Battle(0,0,Battle.Mode.CONVOY);
        int full=convoy.wagon.cargo*Battle.CARGO_VALUE;
        convoy.wagon.arrive(convoy); convoy.wagon.arrive(convoy);
        check(full>0 && convoy.gainedGrain()==full,"one receipt per delivery");
        Battle played=new Battle(0);
        check(played.build(1,0) && played.startWave(),"receipt checkpoint");
        for(int i=0;i<4500 && played.phase==Battle.Phase.WAVE;i++)played.update(FRAME);
        check(played.phase==Battle.Phase.PREP && played.gainedGrain()>=18,"wave income");
        Battle copy=Battle.restore(played.checkpoint());
        check(copy!=null && copy.gainedGrain()==0 && copy.gold==played.gold,"restore balance only");
    }
    private static void testTransactions() {
        Battle battle = new Battle(0);
        int start = battle.gold;
        check(!battle.build(-1, 0) && !battle.build(0, Battle.TOWER_NAMES.length), "reject bad pad/type");
        check(battle.build(0, 0), "build archer");
        check(battle.gold == start - Battle.BUILD_COST[0], "pay exactly once");
        check(!battle.build(0, 2), "one tower per pad");
        int cost = battle.upgradeCost(0);
        check(battle.upgrade(0) && battle.gold == start - Battle.BUILD_COST[0] - cost, "paid upgrade");
        int poor = battle.gold;
        check(!battle.upgrade(0) && !battle.build(1, 2) && battle.gold == poor, "insufficient money unchanged");
        check(!battle.towers[0].eliteFirst && battle.togglePriority(0) && battle.towers[0].eliteFirst,
                "valid occupied pad switches to elite during preparation");
        check(!battle.togglePriority(-1) && !battle.togglePriority(1) && battle.gold == poor, "switch costs nothing");
        int refund = battle.sellValue(0);
        check(battle.canRearrange() && refund==start-poor, "before first wave recover the full upgraded cost");
        check(battle.sell(0) && battle.gold == poor + refund && battle.towers[0] == null, "sell");
        check(!battle.sell(0) && battle.sellValue(0) == 0 && battle.upgradeCost(0) == -1, "no phantom refund");
        check(battle.build(0, 2), "rebuild after sale");
        check(!battle.towers[0].eliteFirst, "rebuilt tower starts on front");
        check(Battle.range(0, 2) > Battle.range(0, 1), "upgrade improves reach");
        check(battle.stars() == 0 && battle.remaining() > 0, "prepare");
        check(battle.startWave() && !battle.canRearrange(), "starting first wave commits the formation");
        check(battle.sellValue(0)==Battle.BUILD_COST[2]*7/10, "in combat only 70 percent is returned");
        for(int front=0;front<4;front++)for(int type=0;type<Battle.TOWER_NAMES.length;type++) {
            Battle trial=new Battle(front,0,true);
            int initial=trial.gold;
            check(trial.build(0,type) && trial.upgrade(0) && trial.upgrade(0), "trial max tower");
            trial=Battle.restore(trial.checkpoint());
            check(trial!=null && trial.sell(0) && trial.gold==initial, "restored setup refunds all three tiers");
            check(!trial.sell(0) && trial.gold==initial,"repeated collection cannot mint extra supplies");
        }
    }

    private static void testOrders() {
        Battle battle = new Battle(1);
        float x = battle.hero.x;
        check(!battle.orderHero(Float.NaN, 30) && !battle.orderHero(-1, 30), "invalid movement ignored");
        check(battle.orderHero(180, 200), "valid move");
        tick(battle, 0.5f);
        check(battle.hero.x < x && battle.hero.x > 180, "hero walks");
        tick(battle, 4);
        check(Math.abs(battle.hero.x - 180) < 0.01f && Math.abs(battle.hero.y - 200) < 0.01f, "hero stops at order");
        check(!battle.cast(0, 0) && battle.startWave() && !battle.startWave(), "wave transition once");
        check(!battle.cast(0, 0) && battle.skillCooldown == 0, "empty cast is free");
        tick(battle, 0.1f);
        Battle.Enemy first = battle.enemies.get(0);
        check(battle.cast(first.x, first.y), "signal hits");
        check(battle.skillCooldown > 14.9f && !battle.cast(first.x, first.y), "cooldown starts");
        check(battle.kills > 0, "immediate kill settlement");
        check(hasEffect(battle, 7), "defeat feedback");
        tick(battle, 1);
        check(battle.skillCooldown < 14.1f && battle.skillCooldown > 13.9f, "cooldown ticks");
    }

    private static boolean hasEffect(Battle battle, int kind) {
        for (Battle.Effect effect : battle.effects) if (effect.type == kind) return true;
        return false;
    }

    private static void testCommanders() {
        Battle blade = new Battle(0), bow = new Battle(0, 1);
        float startX = blade.hero.x;
        for (Battle b : new Battle[] {blade, bow}) {
            b.orderHero(130, 203);
            tick(b, 0.5f);
        }
        check(startX - bow.hero.x > startX - blade.hero.x, "mounted archer reaches threatened front faster");
        for (Battle b : new Battle[] {blade, bow}) {
            tick(b, 6);
            b.startWave();
            b.update(FRAME);
            Battle.Enemy unit = b.enemies.get(0);
            if (b.heroType == 1) {
                check(unit.hp < unit.maxHp && hasEffect(b, 6), "bow fires beyond blade reach");
                float prev = unit.progress;
                b.update(FRAME);
                check(unit.progress > prev, "bow doesn't pin");
            } else {
                check(unit.hp == unit.maxHp && !hasEffect(b, 3), "blade cannot reach across lane");
                b.orderHero(b.stage.path[0][0], b.stage.path[0][1]);
                for (int i = 0; i < 100 && unit.hp == unit.maxHp; i++) b.update(FRAME);
                check(unit.hp < unit.maxHp && hasEffect(b, 3), "blade closes distance and strikes");
                float prev = unit.progress;
                b.update(FRAME);
                check(prev == unit.progress, "blade stops an infantry charge");
            }
        }
    }

    // Keep these probes separate from end-to-end campaigns: they demand exact timing at a shield,
    // sprint or gate boundary that normal input cannot reliably arrange on one chosen frame.
    private static Battle probe(int stageIndex) {
        Battle b = new Battle(stageIndex);
        b.startWave();
        b.update(FRAME);
        b.enemies.clear();
        return b;
    }

    private static Battle.Enemy extra(Battle b, int kind, float speed) {
        Battle.Enemy e = new Battle.Enemy(kind, 999, 100, speed, b.stage);
        b.enemies.add(e);
        return e;
    }

    // Entries use {kind, road distance}. The gate pad can reach the lead formation. Negating HP
    // represents a unit defeated elsewhere during the same tick before this tower can fire.
    private static void targetProbe(int towerType, boolean elite, int expected, float[][] formation) {
        Battle b = probe(0);
        b.hero.x = b.hero.targetX = 40;
        b.hero.y = b.hero.targetY = 420;
        check(b.build(7, towerType), "targeting test post at gate");
        if (elite) check(b.togglePriority(7), "priority switches during wave");
        Battle.Enemy[] units = new Battle.Enemy[formation.length];
        for (int i = 0; i < formation.length; i++) {
            Battle.Enemy e = extra(b, (int) formation[i][0], 0);
            e.progress = b.stage.pathLength - Math.abs(formation[i][1]);
            if (formation[i][1] < 0) e.hp = 0;
            units[i] = e;
        }
        b.update(FRAME);
        Battle.Tower tower = b.towers[7];
        if (expected < 0) {
            check(tower.flash == 0, "no shot with no eligible target");
        } else {
            check(tower.flash == 1 && tower.aimX == units[expected].x && tower.aimY == units[expected].y,
                    "tower " + towerType + " expected formation index " + expected);
        }
    }

    private static void testSiteEffects() {
        for(int type=0;type<Battle.TOWER_NAMES.length;type++) {
            Battle b=new Battle(0);
            b.gold=1200;
            check(b.build(2,type) && hasEffect(b,Battle.Effect.BUILD),"construction dust");
            Battle.Tower tower=b.towers[2];
            Battle.Effect hit=new Battle.Effect(8,tower.x,tower.y,tower.x,tower.y,.4f);
            b.effects.add(hit);
            check(b.build(4,0),"second site");
            Battle.Effect neighbor=b.effects.get(b.effects.size()-1);
            int stores=b.gold,price=b.upgradeCost(2);
            check(b.upgrade(2) && b.gold==stores-price && hasEffect(b,Battle.Effect.RAISE),"raise cue");
            check(b.effects.size()==3 && !b.switchTactic(2) && hasEffect(b,Battle.Effect.RAISE),"early order ignored");
            check(b.upgrade(2) && hasEffect(b,Battle.Effect.CROWN) && !hasEffect(b,Battle.Effect.RAISE),"crown cue");
            stores=b.gold;
            check(!b.upgrade(2) && b.switchTactic(2) && b.switchTactic(2) && !tower.alternate &&
                b.gold==stores && hasEffect(b,Battle.Effect.SWITCH) && b.effects.size()==3,"rapid free switches");
            int refund=b.sellValue(2);
            check(b.sell(2) && b.gold==stores+refund && b.effects.size()==2 &&
                b.effects.contains(neighbor) && b.effects.contains(hit),"only sold site's effect cleared");
            b.advanceEffects(1);
            check(b.effects.isEmpty(),"site effects expire");
        }
    }

    private static void testFocus() {
        for(int type=0;type<Battle.TOWER_NAMES.length;type++) {
            if(type==Battle.CAMP)continue;
            for(int priority=0;priority<2;priority++) {
                Battle b=probe(0);
                b.hero.post(852,239);
                b.build(7,type);
                Battle.Tower tower=b.towers[7];
                tower.eliteFirst=priority==1;
                Battle.Enemy lead=extra(b,0,0),boss=extra(b,3,0),pick=extra(b,1,0);
                lead.progress=b.stage.pathLength-50;
                boss.progress=b.stage.pathLength-119;
                pick.progress=b.stage.pathLength-85;
                int stores=b.gold;
                check(b.designate(pick) && b.focused()==pick && b.inReach()==0,"out of reach until entry");
                b.update(FRAME);
                check(tower.aimX==pick.x && tower.aimY==pick.y && b.inReach()==2,"officer and tower lock "+type);
                check(pick.hp<=83 && b.gold==stores && tower.eliteFirst==(priority==1),"order preserves economy");
                Battle.Enemy oldTarget=priority==1?boss:lead;
                check(b.designate(pick) && b.focused()==null && b.priorityTarget(tower)==oldTarget,"tap again");
                check(b.designate(boss) && b.designate(pick) && b.focused()==pick,"retarget");
                check(!b.designate(null) && !b.designate(new Battle.Enemy(0,1,25,5,b.stage)) &&
                        b.focused()==pick,"no stale enemy");
                pick.x=36;
                check(b.priorityTarget(tower)==oldTarget,"range fallback while order stays active");
                pick.hp=0;
                check(!b.designate(pick) && b.priorityTarget(tower)==oldTarget,"never hit a fallen unit");
                b.update(FRAME);
                check(b.focused()==null && b.priorityTarget(tower)==oldTarget,"resume priority after kill");
                check(b.designate(lead),"target at gate");
                lead.progress=b.stage.pathLength;
                b.update(FRAME);
                check(b.focused()==null && !b.designate(lead),"breach clears order");
            }
        }
        for(int hero=0;hero<Battle.HERO_NAMES.length;hero++) {
            Battle b=new Battle(2,hero,Battle.Mode.SIEGE);
            b.startWave();
            b.update(FRAME);b.enemies.clear();
            Battle.Enemy patient=extra(b,0,0),medic=extra(b,Battle.VANGUARD,0),chief=extra(b,3,0);
            patient.progress=60; medic.progress=45; chief.progress=70;
            b.hero.post(70,270);b.ally.post(70,270);
            b.towers[2]=new Battle.Tower(Battle.CAMP,68,270);
            check(b.designate(medic),"focus on medic");
            b.update(FRAME);
            check(b.inReach()==2 && medic.hp<83,"both commanders, no camp "+hero);
            b.lives=1;
            patient.progress=b.stage.pathLength;
            b.update(FRAME);
            check(b.phase==Battle.Phase.LOST && b.focused()==null && !b.designate(medic),"lost during focus");
        }
        Battle split=probe(0);
        split.hero.post(0,450);split.build(7,0);split.towers[7].level=3;
        Battle.Enemy fore=extra(split,0,0),rear=extra(split,0,0);
        fore.progress=split.stage.pathLength-46;rear.progress=split.stage.pathLength-101;
        split.designate(rear);
        split.update(FRAME);
        check(fore.hp<100 && rear.hp==fore.hp,"second shot must hit a different enemy");
    }
    private static void testPriorities() {
        // Infantry leads. Boss is last. Armored rivals let us test the progress tie-break.
        float[][] all = {{0, 60}, {1, 83}, {2, 111}, {2, 102}, {3, 128}};
        for (int type = 0; type < Battle.TOWER_NAMES.length; type++) {
            if(type==Battle.CAMP) continue; // Its guards engage on the road, not by ranged priority.
            targetProbe(type, false, 0, all);
            targetProbe(type, true, 4, all);
            targetProbe(type, true, 3, Arrays.copyOf(all, 4));
            targetProbe(type, true, 1, Arrays.copyOf(all, 2));
            targetProbe(type, true, 0, new float[][] {{0, 65}, {0, 78}, {3, 510}, {3, 0}, {2, -99}});
            targetProbe(type, true, -1, new float[][] {{3, 600}, {3, 0}, {2, -100}});
        }
        Battle live = probe(0);
        live.build(7, 0);
        live.togglePriority(7);
        live.hero.x = live.hero.targetX = 852;
        live.hero.y = live.hero.targetY = 239;
        Battle.Enemy front = extra(live, 0, 0);
        front.progress = live.stage.pathLength - 65;
        Battle.Enemy boss = extra(live, 3, 0);
        boss.progress = live.stage.pathLength - 115;
        live.update(FRAME);
        check(boss.hp < 100 && front.hp == 83, "hero still strikes front when tower targets boss");
        check(live.priorityTarget(live.towers[7])==boss,"preview marks the elite before switching");
        check(live.togglePriority(7) && !live.towers[7].eliteFirst, "switch to front in midwave");
        int gold = live.gold;
        check(live.priorityTarget(live.towers[7])==front,"preview switches immediately during reload");
        live.update(FRAME);
        check(live.towers[7].aimX == boss.x && live.gold == gold, "switch retains reload and gold");
        tick(live, 0.67f);
        check(live.towers[7].aimX == front.x, "next shot uses the new priority");
    }

    private static void testBossesAndGate() {
        Battle formation=probe(1);
        check(formation.build(0,1),"stone tower at ridge");
        Battle.Enemy fastRider=extra(formation,1,77);
        Battle.Enemy slowRider=extra(formation,1,77);
        Battle.Enemy armor=extra(formation,2,39);
        Battle.Enemy outside=extra(formation,0,53);
        fastRider.progress=142; slowRider.progress=138; slowRider.slow=1;
        armor.progress=132; outside.progress=60;
        formation.update(FRAME);
        check(Math.abs(fastRider.hp-87)<.01f && Math.abs(slowRider.hp-82.84f)<.01f,
                "only free riders evade half the impact");
        check(Math.abs(armor.hp-slowRider.hp)<.01f && outside.hp==100,
                "splash ignores armor, drops off away from the impact and stops at the edge");
        Battle counter=probe(1);
        check(counter.build(0,1),"slow and stone pair");
        Battle.Enemy slowed=extra(counter,1,77);
        slowed.progress=142; slowed.slow=1;
        counter.update(FRAME);
        check(Math.abs(slowed.hp-74)<.01f,"slow restores full direct damage against cavalry");

        Battle shields = probe(0);
        check(shields.build(0, 0), "archer for shield test");
        Battle.Enemy captain = extra(shields, 3, 35);
        captain.progress = 115;
        shields.update(FRAME);
        check(Math.abs(captain.hp - (100 - 13 * 0.64f)) < 0.01f, "shield captain reduces arrows");

        Battle ridge = probe(1);
        Battle.Enemy rider = extra(ridge, 3, 51);
        rider.age = 4.79f;
        ridge.update(FRAME);
        float fast = rider.progress;
        check(ridge.charging(rider), "sprint marker starts with the sprint window");
        rider.age = 2;
        ridge.update(FRAME);
        check(!ridge.charging(rider), "sprint marker gone between bursts");
        check(fast > 1.5f * (rider.progress - fast), "rider crosses into and exits sprint window");

        Battle river = probe(2);
        Battle.Enemy drummer = extra(river, 3, 35);
        Battle.Enemy escort = extra(river, 0, 53);
        river.update(FRAME);
        float withDrum = escort.progress;
        check(escort.hastened && !drummer.hastened, "drummer flags only the escort");
        drummer.progress = 500;
        river.update(FRAME);
        check(!escort.hastened, "escort loses marker outside drum range");
        check(withDrum > 1.2f * (escort.progress - withDrum), "escort is faster only near the drum");

        Battle siege = probe(3);
        Battle.Enemy ram = extra(siege, 3, 35);
        ram.hp = 50;
        siege.update(FRAME);
        float unbroken = ram.progress;
        check(!siege.charging(ram), "ram warning is off at half health");
        ram.hp = 49;
        siege.update(FRAME);
        check(siege.charging(ram), "ram warning is on below half health");
        check(ram.progress - unbroken > 1.5f * unbroken, "ram charges after armor breaks");

        Battle gate = probe(0);
        check(gate.build(7, 1), "final mortar");
        Battle.Enemy escaped = extra(gate, 0, 53);
        escaped.hp = 1;
        escaped.progress = gate.stage.pathLength - 0.02f;
        Battle.Enemy trailing = extra(gate, 0, 53);
        trailing.progress = gate.stage.pathLength - 35;
        gate.update(FRAME);
        check(gate.lives == gate.maxLives - 1 && gate.kills == 0 && trailing.hp < trailing.maxHp,
                "an escaped target cannot be reclaimed by splash on the following unit");
    }

    private static void testGateThreat(int index) {
        Battle battle = probe(index);
        float length = battle.stage.pathLength;
        float[] gate = battle.stage.path[battle.stage.path.length - 1];
        Battle.Enemy scout = extra(battle, 1, 0);
        // At a bend, straight-line distance to the gate is shorter than the road still to travel.
        scout.progress = length - 225.25f;
        battle.update(FRAME);
        check(Math.hypot(scout.x - gate[0], scout.y - gate[1]) < 225 && battle.gateThreat() == null,
                battle.stage.title + " road distance prevents premature alarm");
        scout.progress = length - 225;
        check(battle.gateThreat() == scout, "225-unit entrance included");
        scout.progress -= 0.25f;
        check(battle.gateThreat() == null, "outside gate zone");
        scout.progress = length - 50;
        Battle.Enemy tied = extra(battle, 3, 0);
        tied.progress = scout.progress;
        check(battle.gateThreat() == scout, "stable ties in spawn order");
        tied.progress++;
        check(battle.gateThreat() == tied, "furthest threat by road progress");
        tied.hp = 0;
        check(battle.gateThreat() == scout, "defeated threat falls back before cleanup");
        battle.enemies.remove(scout);
        check(battle.gateThreat() == null, "removed threat is never retained");
        tied.hp = 80;
        tied.progress = length;
        check(battle.gateThreat() == null, "unit at gate already passed");
        tied.progress += 1;
        check(battle.gateThreat() == null, "no lingering warning past gate");
        tied.progress = length - 5;
        for (Battle.Phase phase : new Battle.Phase[] {Battle.Phase.PREP, Battle.Phase.LOST, Battle.Phase.WON}) {
            battle.phase = phase;
            check(battle.gateThreat() == null, "no alarm in " + phase);
        }
    }

    private static void testSpirits() {
        for(Battle.Signal kind:Battle.Signal.values())for(Battle.Mode mode:Battle.Mode.values()) {
            Battle b=new Battle(0,0,mode);
            check(!b.equip(null) && b.signal()==Battle.Signal.BEACON,"default beacon");
            b.skillCooldown=5;
            check(b.equip(kind) && b.signal()==kind && b.skillCooldown==5,"equip keeps cooldown");
            Battle swapped=b.withCommanders(2,b.ally==null?-1:3);
            check(swapped!=null && swapped.signal()==kind && swapped.skillCooldown==5,"officer change preserves support");
            check(b.startWave() && !b.equip(Battle.Signal.DRAGON),"no swaps while fighting");
            b.skillCooldown=0;
            check(!b.cast(350,250) && b.skillCooldown==0,"empty spirit target costs nothing");
            Battle.Enemy inner=extra(b,0,18),edge=extra(b,3,18),outside=extra(b,0,18);
            inner.progress=edge.progress=200;
            inner.x=350;edge.x=350+kind.radius;outside.x=edge.x+.1f;
            inner.y=edge.y=outside.y=250;
            check(b.signalTargets(350,250)==2 && b.cast(350,250),"drawn radius equals live target radius");
            check(inner.hp<100 && edge.hp<100 && outside.hp==100 && b.skillCooldown==15,"only previewed targets hit");
            check(!b.cast(350,250) && b.signalTargets(350,250)==0,"no duplicate summon");
            if(kind!=Battle.Signal.BEACON) {
                Battle.Effect summoned=b.effects.get(b.effects.size()-1);
                check(summoned.type==Battle.Effect.SUMMON && summoned.spirit==kind,"right spirit painted");
            }
            if(kind==Battle.Signal.TIGER) {
                float hp=inner.hp;
                inner.mark(3);inner.damage(10);
                check(inner.marked==4 && inner.markLife==4 && Math.abs(hp-inner.hp-13)<.001f,
                        "falcon and tiger share non-stacking mark, never shorten it");
            }
            if(mode!=Battle.Mode.CAMPAIGN)continue;
            if(kind==Battle.Signal.BIRD)check(Math.abs(inner.hp-16.8f)<.01f,"fire damage");
            if(kind==Battle.Signal.TORTOISE) {
                for(int i=0;i<90;i++) b.update(1f/60);
                check(inner.bound>0 && edge.bound==0 && inner.progress==200 && edge.progress>200,"officers break the root sooner");
                for(int i=0;i<72;i++) b.update(1f/60);
                check(inner.bound==0 && inner.progress>200,"root expires");
            }
            if(kind==Battle.Signal.DRAGON) {
                b.update(.5f);
                check(inner.progress<135 && edge.progress>155 && edge.progress<180,"wave pushes leader less");
            }
        }
    }

    private static void testSignalPreview() {
        Battle battle = probe(0);
        final float x = 450, y = 255;
        check(battle.signalTargets(x, y) == 0 && !battle.cast(x, y) && battle.skillCooldown == 0,
                "empty preview agrees with empty cast");
        // Place a cluster at both sides of the exact radius with a dead and an escaped unit layered on it.
        Battle.Enemy[] units = new Battle.Enemy[5];
        float[] offsets = {0, Battle.SKILL_RADIUS, Battle.SKILL_RADIUS + 0.25f, 0, 0};
        for (int i = 0; i < units.length; i++) {
            units[i] = extra(battle, i % 4, 0);
            units[i].x = x + offsets[i];
            units[i].y = y;
        }
        units[3].hp = 0;
        units[4].progress = battle.stage.pathLength;
        check(battle.signalTargets(-1, y) == 0 && !battle.cast(-1, y), "off-field aim rejects preview and cast");
        check(battle.signalTargets(Float.NaN, y) == 0 && !battle.cast(Float.NaN, y), "NaN aim rejected");
        battle.phase = Battle.Phase.PREP;
        check(battle.signalTargets(x, y) == 0 && !battle.cast(x, y), "preparation cannot signal");
        battle.phase = Battle.Phase.WAVE;
        check(battle.signalTargets(x, y) == 2 && battle.signalTargets(x, y) == 2 && battle.skillCooldown == 0,
                "counted only live marchers on or inside the circle, without consuming");
        check(battle.cast(x, y) && units[0].hp < 100 && units[1].hp < 100 && units[2].hp == 100
                && units[3].hp == 0 && units[4].hp == 100, "actual damage matches reticle cohort");
        check(battle.signalTargets(x, y) == 0 && !battle.cast(x, y), "cooldown disables preview and action together");
    }

    private static void testLastBendOrders(int index) {
        Battle battle = probe(index);
        Battle.Enemy raider = extra(battle, 0, 0);
        raider.progress = battle.stage.pathLength - 148;
        battle.update(FRAME);
        check(battle.gateThreat() == raider, "live threat at the final bend");
        check(battle.orderHero(raider.x, raider.y), "hero accepts actual last-bend location");
        check(battle.rally(raider.x, raider.y), "guards accept last-bend road rally");
        for (int i = 0; i < 120 && !hasEffect(battle, 8); i++) battle.update(FRAME);
        check(hasEffect(battle, 8) && battle.guards.size() == 2, "deployed guards physically reach and hit the raider");
        tick(battle, 0.4f);
        check(battle.hero.x == battle.hero.targetX && battle.hero.y == battle.hero.targetY && raider.hp <= 76,
                "hero adds a blade strike at the last bend");
        float hp = raider.hp;
        check(battle.cast(raider.x, raider.y) && raider.hp < hp, "signal reaches the threatened gate approach");
        if (raider.hp <= 0) check(battle.gateThreat() == null, "defeating the last threat clears the warning");
    }

    private static float routeDistance(float[] point, float[][] route) {
        double best = Double.MAX_VALUE;
        for (int j = 1; j < route.length; j++) {
            float dx = route[j][0] - route[j - 1][0];
            float dy = route[j][1] - route[j - 1][1];
            float px = point[0] - route[j - 1][0];
            float py = point[1] - route[j - 1][1];
            float t = Math.max(0, Math.min(1, (px * dx + py * dy) / (dx * dx + dy * dy)));
            best = Math.min(best, Math.hypot(px - t * dx, py - t * dy));
        }
        return (float) best;
    }

    private static void testMap(Battle.Stage stage) {
        for (float[] pad : stage.pads) {
            check(pad[0] >= 32 && pad[0] <= 928 && pad[1] >= 42 && pad[1] <= 438, "touchable pad");
            float d=Float.POSITIVE_INFINITY;
            for(Battle.Road road:stage.roads)d=Math.min(d,routeDistance(pad,road.path));
            check(d >= 36 && d < Battle.range(2, 1), stage.title + " pad separated and useful: " + d);
        }
        for(Battle.Road road:stage.roads)
            check(road.pathLength>960 && road.pathLength<1700, "fair route length");
    }

    private static void testFormationsAndGuards() {
        Battle march=new Battle(0);
        check(!march.rally(180,255),"guards called only in battle");
        march.startWave(); tick(march,1.25f);
        check(march.enemies.size()==3,"three files arrive before the gap between groups");
        float[] road=new float[4];
        float lastOffset=-20;
        for(Battle.Enemy e:march.enemies) {
            march.stage.nearestRoad(e.x,e.y,road);
            float offset=(e.x-road[0])*road[2]+(e.y-road[1])*road[3];
            check(offset>lastOffset+4 && Math.abs(offset)<=11,"units occupy separate files inside the road");
            lastOffset=offset;
        }
        check(march.build(0,1),"forward post available");
        check(!march.rally(Float.NaN,260) && !march.guardsCalled,"invalid aim does not spend call");
        check(march.rally(157,246) && march.guards.size()==2,"project two guards to the road");
        check(!march.rally(930,220),"one call per wave");
        Battle.Tower tower=march.towers[0];
        for(Battle.Guard g:march.guards) {
            check(Math.hypot(g.x-tower.x,g.y-tower.y)<7,"origin is the closest friendly post");
            check(routeDistance(new float[]{g.rallyX,g.rallyY},march.stage.path)<11,"rally snaps to the near road");
        }
        Battle block=probe(0);
        check(block.rally(190,287),"front can be rallied with zero towers");
        block.hero.x=block.hero.targetX=890; block.hero.y=block.hero.targetY=410;
        Battle.Guard guard=block.guards.get(0);
        guard.x=guard.rallyX; guard.y=guard.rallyY;
        Battle.Guard second=block.guards.get(1);
        second.x=second.rallyX; second.y=second.rallyY;
        Battle.Enemy lead=new Battle.Enemy(0,21,500,53,block.stage);
        Battle.Enemy flank=new Battle.Enemy(0,22,500,53,block.stage);
        lead.progress=175; flank.progress=180;
        block.enemies.add(lead); block.enemies.add(flank);
        for(int i=0;i<75 && (guard.opponent==0 || second.opponent==0);i++) block.update(FRAME);
        check(guard.opponent!=0 && second.opponent!=0 && guard.opponent!=second.opponent,"two distinct melee engagements");
        float blocked=lead.progress; block.update(FRAME);
        check(lead.progress==blocked && lead.hp<lead.maxHp && hasEffect(block,8),"guard blocks and strikes");
        tick(block,7);
        check(block.guards.isEmpty() && !block.rally(100,260),"spent guards withdraw and cannot be recalled");
        Battle bossBattle=probe(0); bossBattle.rally(190,287);
        for(Battle.Guard g:bossBattle.guards){g.x=g.rallyX; g.y=g.rallyY;}
        Battle.Enemy boss=new Battle.Enemy(3,23,500,35,bossBattle.stage);
        boss.progress=173; bossBattle.enemies.add(boss);
        tick(bossBattle,.6f);
        check(boss.hp<boss.maxHp && boss.progress>193,"boss takes spear damage and keeps moving");
        Battle next=new Battle(0);
        next.build(1,0); next.build(3,1); next.startWave(); next.rally(220,310);
        for(int i=0;i<60*90 && next.phase==Battle.Phase.WAVE;i++) next.update(FRAME);
        check(next.phase==Battle.Phase.PREP && next.guards.isEmpty() && !next.guardsCalled,"wave releases temporary defenders");
        next=Battle.restore(next.checkpoint());
        check(next!=null && next.startWave() && next.rally(300,330),"restored wave starts with a fresh call");
    }

    private static void testFrameRates() {
        Battle fast = new Battle(2), slow = new Battle(2);
        for (Battle b : new Battle[] {fast, slow}) {
            b.build(1, 0);
            b.build(3, 1);
            b.startWave();
        }
        for (int i = 0; i < 600; i++) fast.update(FRAME);
        for (int i = 0; i < 300; i++) slow.update(1f / 30f);
        check(fast.gold == slow.gold && fast.lives == slow.lives && fast.kills == slow.kills, "30/60Hz counts");
        check(fast.enemies.size() == slow.enemies.size() && !fast.enemies.isEmpty(), "30/60Hz targets");
        for (int i = 0; i < fast.enemies.size(); i++) {
            check(Math.abs(fast.enemies.get(i).progress - slow.enemies.get(i).progress) < 0.05f, "30/60Hz movement");
            check(fast.enemies.get(i).hp == slow.enemies.get(i).hp, "30/60Hz damage");
        }
        float time = fast.time;
        fast.update(-1f);
        fast.update(Float.NaN);
        fast.update(Float.POSITIVE_INFINITY);
        check(fast.time == time, "corrupt frame time ignored");
    }

    private static void testCheckpoint() {
        Battle b = new Battle(0);
        check(b.build(0, 0) && b.upgrade(0), "save an upgraded tower");
        check(b.orderHero(470, 207), "save a movement order");
        b.update(0.025f);
        String initial = b.checkpoint();
        Battle first = Battle.restore(initial);
        check(first != null && first.checkpoint().equals(initial), "exact new prep round trip");
        check(first.sellValue(0) == b.sellValue(0), "restored spent investment");
        check(b.withCommander(-1)==null && b.withCommander(Battle.HERO_NAMES.length)==null,
                "no invalid swaps");
        for(int commander=0;commander<Battle.HERO_NAMES.length;commander++) {
            Battle swapped=b.withCommander(commander);
            check(swapped!=null && swapped.heroType==commander && swapped.towers[0]!=b.towers[0]
                    && swapped.withCommander(b.heroType).checkpoint().equals(initial),
                    "changing commander preserves formation, orders and resources independently");
        }
        check(Battle.restore(null) == null && Battle.restore("") == null, "reject missing data");
        check(Battle.restore(new String(new char[1200])) == null && Battle.restore("SG4|0") == null, "oversize and version");
        // Concrete samples from the old formats: tower slot has six fields rather than seven.
        String oldHeader = "|0|0|12|17|0|830.0|270.0|830.0|270.0|0.0|0.0|-1|0.0|0.0|0.0";
        String oldSlots = "|0,2,0.0,189.0,208.0,0.0|-|-|-|-|-|-|-";
        Battle oldBlade = Battle.restore("SG1" + oldHeader + oldSlots);
        Battle oldBow = Battle.restore("SG2" + oldHeader + oldSlots + "|1");
        check(oldBlade != null && oldBlade.heroType == 0 && !oldBlade.towers[0].eliteFirst
                && oldBlade.sellValue(0) == 108, "genuine SG1 restores cost for a full preparation refund");
        check(oldBlade.startWave() && oldBlade.sellValue(0)==75, "legacy combat still refunds 70 percent");
        check(oldBow != null && oldBow.heroType == 1 && !oldBow.towers[0].eliteFirst
                && oldBow.towers[0].level == 2 && oldBow.checkpoint().startsWith("SG3|"), "genuine SG2 migrates");
        check(oldBow.togglePriority(0) && Battle.restore(oldBow.checkpoint()).towers[0].eliteFirst,
                "a migrated tower can switch and save");
        Battle mounted = new Battle(0, 1);
        String mountedSave = mounted.checkpoint();
        check(Battle.restore(mountedSave).heroType == 1 && mountedSave.equals(Battle.restore(mountedSave).checkpoint()),
                "SG3 round trip preserves mounted commander");
        check(Battle.restore(mountedSave.substring(0, mountedSave.lastIndexOf('|') + 1) + Battle.HERO_NAMES.length) == null,
                "unknown commander rejected");
        String[] fields = initial.split("\\|");
        fields[6] = "NaN";
        check(Battle.restore(String.join("|", fields)) == null, "reject NaN");
        fields = initial.split("\\|");
        fields[16] = "2,9000,0,1,2,0,0";
        check(Battle.restore(String.join("|", fields)) == null, "reject bad tower");
        for (String flag : new String[] {"", "2", "-1", "+1", "00", "true", "0,1"}) {
            fields = initial.split("\\|");
            fields[16] = "0,2,0,189,208,0," + flag;
            check(Battle.restore(String.join("|", fields)) == null, "strict priority flag " + flag);
        }
        fields = initial.split("\\|");
        fields[4] = "100000";
        check(Battle.restore(String.join("|", fields)) == null, "reject impossible economy");
        check(b.togglePriority(0) && b.towers[0].eliteFirst, "save an elite-first tower");
        b.startWave();
        check(b.checkpoint() == null, "cannot checkpoint live enemies");
        check(b.withCommander(1)==null, "cannot swap during combat");
        for (int i = 0; i < 60 * 90 && b.phase == Battle.Phase.WAVE; i++) b.update(FRAME);
        check(b.wave == 1 && b.phase == Battle.Phase.PREP, "round cleared");
        String second = b.checkpoint();
        check(b.withCommander(1)==null, "commander locked after the first wave");
        Battle resume = Battle.restore(second);
        check(resume != null && resume.towers[0].eliteFirst && second.equals(resume.checkpoint()), "combat prep round trip");
        check(b.startWave() && resume.startWave(), "restart from identical boundary");
        for (int i = 0; i < 60 * 90 && b.phase == Battle.Phase.WAVE; i++) {
            b.update(FRAME);
            resume.update(FRAME);
            check(b.kills == resume.kills && b.gold == resume.gold && b.lives == resume.lives
                    && b.enemies.size() == resume.enemies.size(), "post-restore simulation matches");
        }
        check(b.phase == resume.phase && b.phase == Battle.Phase.PREP
                && b.checkpoint().equals(resume.checkpoint()), "next wave produces identical checkpoint");
    }

    // This strategy invokes only player commands and live screen-visible targeting data.
    private static void plan(Battle battle) {
        int[] pads = {1, 3, 4, 5, 6, 0, 2, 7};
        int[] types = {0, 1, 2, 0, 1, 0, 2, 0};
        for (int i = 0; i < pads.length; i++) {
            if (battle.towers[pads[i]] == null) {
                if (!battle.build(pads[i], types[i])) return;
            }
        }
        for (int level = 1; level < Battle.MAX_LEVEL; level++) {
            for (int pad : pads) {
                if (battle.towers[pad].level == level && !battle.upgrade(pad)) return;
            }
        }
    }

    // A simple, reproducible build order. Never spend or move the commander mid-wave.
    private static Battle campaignWithOrders(int front,boolean mixedAndActive) {
        Battle battle=new Battle(front,1,Battle.Mode.CAMPAIGN);
        int[] pads={1,3,4,5,6,0,2,7};
        int[] mix={0,1,2,0,1,0,2,0};
        for(int tick=0;tick<60*600;tick++) {
            if(battle.phase==Battle.Phase.PREP) {
                for(int i=0;i<pads.length;i++) {
                    int p=pads[i];
                    if(battle.towers[p]==null && !battle.build(p,mixedAndActive?mix[i]:0))break;
                }
                for(int level=1;level<=2;level++)for(int p:pads)
                    if(battle.towers[p]!=null && battle.towers[p].level==level)battle.upgrade(p);
                check(battle.startWave(),"campaign pressure start");
            }
            if(battle.phase!=Battle.Phase.WAVE)return battle;
            if(mixedAndActive && battle.enemies.size()>=4) {
                Battle.Enemy lead=battle.enemies.get(1);
                battle.cast(lead.x,lead.y);
                battle.callAid();
            }
            battle.update(1/60f);
        }
        throw new AssertionError("campaign time limit "+front);
    }
    private static void testCampaignPressure() {
        for(int front=0;front<Battle.STAGES.length;front++) {
            Battle active=campaignWithOrders(front,true);
            check(active.phase==Battle.Phase.WON && active.lives==active.maxLives,
                    "mixed towers and timed orders can defend "+front);
            Battle passive=campaignWithOrders(front,false);
            if(front==0)check(passive.phase==Battle.Phase.WON,"first campaign accessible without orders");
            if(front>=2)check(passive.lives<passive.maxLives,"late formations pressure passive archer line "+front);
        }
    }

    private static void testBriefings() {
        int[][] plan={{1,2,4,3},{1,-1,4,5,3},{2,-1,4,5,3},{2,-1,4,5,-1,3}};
        for(Battle.Mode mode:Battle.Mode.values())for(int front=0;front<Battle.STAGES.length;front++) {
            Battle b=new Battle(front,0,mode);
            for(int i=0;i<b.totalWaves;i++) {
                b.wave=i;
                int kind=b.briefingKind();
                int expected=mode==Battle.Mode.CAMPAIGN?plan[front][i]:(i==b.totalWaves-1?3:-1);
                check(kind==expected && (kind<0 || b.nextWaveRoster()[kind]>0),"scout introduces only real threats");
                if(kind==3)check(b.nextRoadKind(b.nextBossRoad(),3)==1,"commander shown on the correct road");
            }
            b.phase=Battle.Phase.WAVE;
            check(b.briefingKind()==-1,"scout never interrupts a live wave");
        }
    }

    private static void testCampaign(int index,int commander,boolean defend,Battle.Mode mode) {
        Battle battle=new Battle(index,commander,mode);
        boolean sortie=battle.showdown;
        Battle.Stage stage = battle.stage;
        if(sortie) {
            check(battle.lives==1 && battle.totalWaves==1 && battle.gold>=300,"last line rules");
            String data=battle.checkpoint();
            check(data.startsWith("SD1|") && Battle.restore(data).showdown,"sortie restore");
            check(Battle.restore(data.replaceFirst("SD1","SG3"))==null,"cannot launder starting stores");
            check(Battle.restore(data.replaceFirst("\\|0\\|1\\|","|1|1|"))==null,"sortie rejects later waves");
        }
        int observedBoss = 0, elapsedFrames = 0;
        int[] expected = null, seen = null;
        int upper=0,lower=0,seenUpper=0,seenLower=0,bossLane=0;
        int[][] laneCounts=new int[stage.roads.length][Battle.TROOP_TYPES];
        Set<Integer> waveIds = new HashSet<>();
        while (battle.phase == Battle.Phase.PREP || battle.phase == Battle.Phase.WAVE) {
            if (defend && elapsedFrames % 60 == 0) plan(battle);
            if (battle.phase == Battle.Phase.PREP) {
                expected = battle.nextWaveRoster();
                int total = 0;
                for (int count : expected) total += count;
                check(expected.length == Battle.TROOP_TYPES && total == battle.remaining(), "forecast cardinality");
                if(mode==Battle.Mode.CAMPAIGN) {
                    int number=battle.wave+1;
                    check(total==4+number*2+index+(number==battle.totalWaves?1:0),
                            "campaign counts must remain compatible with older checkpoints");
                }
                check((expected[Battle.VANGUARD]>0)==(mode!=Battle.Mode.CAMPAIGN || battle.wave>=2),
                        "every advanced wave introduces its own front's specialist");
                check(expected[3] == (battle.wave + 1 == battle.totalWaves ? 1 : 0), "boss forecast");
                upper=battle.nextRoadCount(0);lower=battle.nextRoadCount(1);
                seenUpper=seenLower=0;
                check(upper+lower==total && upper>0 && (lower>0)==(mode.paired()),"entry forecast");
                bossLane=battle.nextBossRoad();
                for(int k=0;k<Battle.TROOP_TYPES;k++) {
                    int subtotal=0;
                    for(int lane=0;lane<stage.roads.length;lane++) {
                        laneCounts[lane][k]=battle.nextRoadKind(lane,k);
                        subtotal+=laneCounts[lane][k];
                    }
                    check(subtotal==expected[k],"per-road forecast totals");
                }
                check(battle.nextRoadKind(-1,0)==0 && battle.nextRoadKind(2,0)==0 &&
                        battle.nextRoadKind(0,-1)==0 && battle.nextRoadKind(0,Battle.TROOP_TYPES)==0,"invalid scouting indices");
                if(mode.paired()) {
                    boolean siege=mode==Battle.Mode.SIEGE,night=mode==Battle.Mode.NIGHT;
                    check(battle.checkpoint().startsWith(siege?"SR1|":night?"SN1|":"SP3|") && Battle.restore(battle.checkpoint()).mode==mode,
                            "two-road checkpoints keep the selected mode");
                    check(battle.totalWaves==(siege || night?4:3) && battle.maxLives==(siege?3:5),"paired defense rules");
                    check(battle.approach(0).equals(siege?"서쪽":"윗길") &&
                            battle.approach(1).equals(siege?"동쪽":"아랫길"),"scout directions");
                }
                battle.nextWaveRoster()[0] = -100;
                check(Arrays.equals(expected, battle.nextWaveRoster()), "preview does not mutate the upcoming wave");
                if (commander == 1 && defend) {
                    battle = Battle.restore(battle.checkpoint());
                    check(battle != null && Arrays.equals(expected, battle.nextWaveRoster()), "restored roster");
                }
                seen = new int[Battle.TROOP_TYPES];
                waveIds.clear();
                check(battle.startWave(), "next wave");
                check(battle.nextRoadKind(0,0)==0,"no stale per-road forecast in battle");
                check(battle.gateThreat() == null, "new wave opens without a retained gate warning");
                check(Arrays.equals(battle.nextWaveRoster(), new int[Battle.TROOP_TYPES]), "no future intelligence after wave starts");
            }
            battle.update(FRAME);
            for (Battle.Enemy enemy : battle.enemies) {
                if (waveIds.add(enemy.id)) {
                    seen[enemy.kind]++;
                    check(--laneCounts[enemy.road==stage.roads[0]?0:1][enemy.kind]>=0,"spawn on forecast road");
                    if(enemy.kind==Battle.VANGUARD)
                        check(enemy.wards==(index==3?2:0),"only the Tang specialist spawns with two wards");
                    if(enemy.road==stage.roads[0])seenUpper++;
                    else seenLower++;
                    if(enemy.kind==3)check(enemy.road==stage.roads[bossLane],"chief takes the predicted approach");
                }
                if(enemy.kind==3 && battle.phase==Battle.Phase.WAVE) check(battle.boss()==enemy,"live boss link");
            }
            if (elapsedFrames++ % 30 == 0) {
                Battle.Enemy leader = null;
                for (Battle.Enemy e : battle.enemies) {
                    if (e.kind == 3) observedBoss = e.id;
                    if (leader == null || e.toGate()<leader.toGate()) leader = e;
                }
                if(defend && leader!=null && !battle.guardsCalled && leader.progress>stage.pathLength*.14f)
                    battle.rally(Math.min(948,leader.x+52),leader.y);
                if (defend && leader != null && leader.progress > stage.pathLength * 0.36) {
                    if (commander == 0) battle.orderHero(leader.x + 20, leader.y);
                    else battle.orderHero(Math.min(930, leader.x + 88), Math.min(424, leader.y + 54));
                    if (battle.skillCooldown <= 0 && (battle.enemies.size() >= 3 || leader.kind == 3)) {
                        battle.cast(leader.x, leader.y);
                    }
                }
            }
            if (battle.phase == Battle.Phase.PREP || battle.phase == Battle.Phase.WON) {
                check(battle.gateThreat() == null, "cleared wave releases the warning");
                check(Arrays.equals(expected, seen), stage.title + " forecast matches every actual spawn in wave " + battle.wave);
                check(seenUpper==upper && seenLower==lower,"counts match on each road");
            }
            check(elapsedFrames < 60 * 360, "wave always resolves");
        }
        if (defend) {
            check(observedBoss != 0, "boss observed during play");
            check(battle.phase == Battle.Phase.WON && (mode!=Battle.Mode.CAMPAIGN?battle.stars()==0:battle.stars()>0),
                    stage.title + " winnable, lives=" + battle.lives+", sortie="+sortie+", hero="+commander);
            check(battle.wave == battle.totalWaves, "no early win");
            if(sortie) check(battle.kills==Arrays.stream(expected).sum(),"perfect defense required");
        } else {
            check(battle.phase == Battle.Phase.LOST && battle.stars() == 0 && battle.lives == 0, "no-defense loss");
            check(battle.breachKind>=0 && !battle.defenseTip().isEmpty(),"useful failure reason");
        }
        check(battle.boss()==null,"no stuck boss on result");
        float endTime = battle.time;
        int endGold = battle.gold;
        check(!battle.build(0, 0) && !battle.upgrade(0) && !battle.sell(0) && !battle.togglePriority(0) && !battle.switchTactic(0) &&
              !battle.orderHero(460, 220) && !battle.cast(460, 220) && !battle.startWave(), "terminal state immutable");
        check(Arrays.equals(battle.nextWaveRoster(), new int[Battle.TROOP_TYPES]), "no preview after result");
        check(battle.gateThreat() == null, "results release the gate warning");
        tick(battle, 2);
        check(battle.time == endTime && battle.gold == endGold, "terminal clock frozen");
        System.out.println(stage.faction+" "+mode.title+" "+Battle.HERO_NAMES[commander]+" "+battle.phase+" wave="+battle.wave+"/"+battle.totalWaves
                + " integrity=" + battle.lives + " kills=" + battle.kills + " seconds=" + Math.round(battle.time));
    }

    private static void testCamp() {
        for(int map=0;map<Battle.MAP_COUNT;map++)for(int i=0;i<8;i++) {
            Battle b=new Battle(map%4,1,Battle.Mode.values()[map/4]);
            check(b.build(i,Battle.CAMP),"camp on "+map+" / "+i);
            Battle.Tower t=b.towers[i];
            check(!b.togglePriority(i) && !b.moveCamp(i,-1,130) && !b.moveCamp(i,Float.NaN,117),"special orders");
            check(!b.moveCamp(i,t.x<480?945:30,240),"distant rally refused");
            float[] road=new float[4];
            b.stage.nearestRoad(t.x,t.y,road);
            check(Math.hypot(road[0]-t.aimX,road[1]-t.aimY)<.05f,"starts on closest road");
            float x=t.aimX,y=t.aimY;
            check(b.moveCamp(i,x+8,y+8),"nearby rally");
            String save=b.checkpoint();
            Battle copy=Battle.restore(save);
            check(copy!=null && save.equals(copy.checkpoint()),"camp checkpoint "+save);
            Battle changed=b.withCommander(Battle.DRUMMER);
            check(changed!=null && changed.mode==b.mode && changed.gold==b.gold
                    && t.aimX==changed.towers[i].aimX && t.aimY==changed.towers[i].aimY,
                    "switching commanders preserves the chosen rally point in either mode");
            String[] fields=save.split("\\|");
            fields[i+16]="3,1,0,0,0,0,0";
            check(Battle.restore(String.join("|",fields))==null,"disallow off-road camp");
            check(b.guards.size()==0 && b.startWave() && b.guards.size()==1 && !b.guardsCalled,"camp deploys on wave");
            tick(b,.9f);
            check(b.priorityTarget(t)==null && !b.guards.get(0).marching(),"guard at rally");
            check(b.rally(x,y) && b.guards.size()==3,"can still call reinforcements");
            b.gold=300;
            check(b.upgrade(i),"camp upgrade");
            tick(b,.02f);
            check(t.detachment()==2 && b.guards.size()==4 && b.guards.get(0).file!=b.guards.get(3).file,"two posts");
            check(b.moveCamp(i,x,y),"reposition in battle");
            check(b.sell(i) && b.guards.size()==2 && b.guards.get(0).home==null && b.guardsCalled,"sell removes only its detachment");
            check(!b.moveCamp(i,x,y),"cannot move a sold camp");
        }
        Battle b=new Battle(0);
        b.build(0,Battle.CAMP);
        b.startWave();
        tick(b,3.2f);
        Battle.Guard g=b.guards.get(0);
        check(g.life<10,"intercepts and takes damage");
        g.life=.01f;
        tick(b,1.4f);
        check(b.guards.isEmpty(),"guard withdraws before replacement");
        tick(b,6.3f);
        check(b.guards.size()==1 && b.guards.get(0)!=g,"automatic replacement");
        tick(b,34);
        check(b.phase==Battle.Phase.PREP && b.guards.isEmpty(),"tactical units cleared");
        Battle next=Battle.restore(b.checkpoint());
        check(next!=null && next.startWave() && next.guards.size()==1,"recruits at next wave");
    }

    private static void testTalentsAndKeep() {
        int[] proc={12,13,15,17,Battle.Effect.BRAND,Battle.Effect.PULSE,Battle.Effect.BLOOM,Battle.Effect.HUSH};
        for(int hero=0;hero<Battle.HERO_NAMES.length;hero++) {
            Battle b=new Battle(0,hero);
            check(b.gateDamage()==0,"healthy gate");
            b.lives=8; check(b.gateDamage()==1,"stone damage");
            b.lives=4; check(b.gateDamage()==2,"critical gate");
            check(new Battle(3,hero,true).gateDamage()==0,"1/1 is full");
            b.startWave(); b.update(FRAME); b.enemies.clear();
            b.hero.x=b.hero.targetX=141; b.hero.y=b.hero.targetY=263;
            Battle.Enemy[] crowd=new Battle.Enemy[5];
            for(int i=0;i<5;i++) {
                Battle.Enemy e=new Battle.Enemy(hero==Battle.FALCON && i==2?3:0,800+i,500,0,b.stage);
                e.progress=i==4?580:110-i*4;
                b.enemies.add(e); crowd[i]=e;
            }
            int attacks=0, previous=0;
            for(int frame=0;frame<220 && attacks<4;frame++) {
                b.update(FRAME);
                if(b.hero.hits!=previous) {attacks++;previous=b.hero.hits;}
                check(hasEffect(b,proc[hero])==(attacks==4),"skill on fourth strike for "+hero);
            }
            check(attacks==4 && b.hero.hits==0,"repeat cadence");
            check(crowd[4].hp==500,"offsite unaffected");
            if(hero==0)check(crowd[1].hp==488 && crowd[3].hp==488,"circular sweep");
            if(hero==1)check(crowd[1].hp==489 && crowd[2].hp==489 && crowd[3].hp==500,"three distinct shots");
            if(hero==Battle.DRUMMER) {
                check(b.inspired(141,300) && !b.inspired(291,263),"drum influence");
                tick(b,2.2f);check(!b.inspired(141,300),"drum timeout");
            }
            if(hero==Battle.FROST)check(crowd[1].slow>=1.7f && crowd[3].hp==493,"frost group slow");
            if(hero==Battle.LOTUS)check(crowd[1].hp==492 && crowd[3].hp==492,"lotus area");
            if(hero==Battle.LANTERN)check(crowd[1].muted>1.9f && crowd[3].hp==493,"lantern seals crowd");
            if(hero==Battle.FALCON) {
                check(crowd[2].marked>2.9f && crowd[2].hp==448 && crowd[0].marked==0 &&
                        crowd[0].hp==500,"dive prioritises the boss over the front and marks only it");
                float health=crowd[2].hp;
                crowd[2].damage(10);
                check(crowd[2].hp==health-13,"allied attacks benefit from mark");
                b.hero.post(860,230); tick(b,3.1f);
                check(crowd[2].marked==0,"mark wears off");
            }
            if(hero==Battle.WARDEN) {
                float distance=crowd[1].progress;
                tick(b,.32f);
                check(crowd[1].hp==492 && Math.abs(crowd[1].progress-distance+42)<.05f,
                        "shield displaces a group up its own road");
            }
        }
    }

    private static void testStrongholds() {
        for(int type=0;type<4;type++) {
            Battle b=probe(0);
            b.gold=440;
            check(b.build(0,type)&&b.upgrade(0)&&b.upgrade(0),"max tower "+type);
            check(!b.upgrade(0) && b.upgradeCost(0)<0,"tier cap");
            Battle.Enemy[] line=new Battle.Enemy[4];
            for(int i=0;i<4;i++) {
                line[i]=extra(b,0,1);
                line[i].progress=151-i*23;
            }
            b.update(FRAME);
            if(type==0) {
                float hp=100-Battle.attackPower(0,3);
                check(Math.abs(line[0].hp-hp)<.01f && Math.abs(line[1].hp-hp)<.01f,
                        "two distinct targets take normal damage");
                check(line[2].hp==100 && line[3].hp==100,"only the two leading troops get hit");
            } else if(type==1) {
                check(hasEffect(b,18) && line[1].hp<100,"mortar sends shock through the group");
                float stopped=line[1].progress, outside=line[3].progress;
                tick(b,.24f);
                check(stopped==line[1].progress && line[3].progress>outside,"stun bound by radius");
                tick(b,.25f);
                check(line[1].progress>stopped,"stun releases");
            } else if(type==2) {
                check(hasEffect(b,19) && line[0].slow>line[1].slow && line[2].slow>0,"chain spreads");
                check(line[1].hp==line[2].hp && line[1].hp>line[0].hp && line[1].hp<100,"both secondary targets");
                check(line[3].hp==100 && line[3].slow==0,"chain stops after two jumps");
            } else {
                check(b.guards.size()==3 && b.towers[0].detachment()==3,"three separate posts");
                for(int i=0;i<3;i++)for(int j=i+1;j<3;j++) {
                    Battle.Guard a=b.guards.get(i),z=b.guards.get(j);
                    check(Math.hypot(a.rallyX-z.rallyX,a.rallyY-z.rallyY)>12,"troops stand apart");
                }
            }
        }
    }
    private static void testTwoRoads(int index) {
        Battle b=new Battle(index,0,Battle.Mode.PINCER);
        Battle.Road a=b.stage.roads[0],z=b.stage.roads[1];
        check(a.path[0][1]<z.path[0][1] && Arrays.equals(a.path[a.path.length-1],z.path[z.path.length-1]),
                "scout has upper and lower entrances and a common gate");
        check(b.nextRoadCount(-1)==0 && b.nextRoadCount(2)==0 && b.nextBossRoad()==-1,"first wave is safe to scout");
        check(b.startWave() && b.nextRoadCount(0)==0 && b.nextRoadCount(1)==0 && b.nextBossRoad()==-1,
                "no stale scouts after dispatch");
        b.update(FRAME); b.enemies.clear();
        Battle.Road longer=a.pathLength>z.pathLength?a:z, shorter=longer==a?z:a;
        float gap=longer.pathLength-shorter.pathLength;
        check(gap>.01f,"routes have different march distances");
        Battle.Enemy far=new Battle.Enemy(2,11,100,0,longer);
        Battle.Enemy near=new Battle.Enemy(0,12,100,0,shorter);
        far.progress=longer.pathLength-50-Math.min(22,gap*.5f);
        near.progress=shorter.pathLength-50;
        check(far.progress>near.progress && far.toGate()>near.toGate(),"raw march distance would choose the wrong lane");
        b.enemies.add(far); b.enemies.add(near); b.update(FRAME);
        float[] gate=a.path[a.path.length-1];
        Battle.Tower post=new Battle.Tower(0,gate[0],gate[1]);
        check(b.gateThreat()==near && b.priorityTarget(post)==near,"gate and tower agree on the closest threat");
        post.eliteFirst=true;
        check(b.priorityTarget(post)==far && b.gateThreat()==near,"elite override is local to the post");
        check(b.signalTargets(gate[0],gate[1])==2,"beacon reaches both approaches at the shared gate");
        far.hp=0;
        check(b.priorityTarget(post)==near,"defeated elite does not draw fire");
        near.progress=shorter.pathLength;
        check(b.gateThreat()==null && b.priorityTarget(post)==null && b.signalTargets(gate[0],gate[1])==0,
                "expired enemies draw no attacks from either road");

        Battle fort=new Battle(index,1,Battle.Mode.PINCER);
        int pad=-1;
        float[] high=new float[4],low=new float[4];
        for(int i=0;i<fort.towers.length;i++) {
            float[] spot=fort.stage.pads[i];
            float da=a.nearestRoad(spot[0],spot[1],high,Float.MAX_VALUE);
            float dz=z.nearestRoad(spot[0],spot[1],low,Float.MAX_VALUE);
            if(Math.max(da,dz)<134*134 && Math.hypot(high[0]-low[0],high[1]-low[1])>70) {pad=i;break;}
        }
        check(pad>=0 && fort.build(pad,Battle.CAMP),"central camp can defend either approach");
        check(fort.moveCamp(pad,low[0],low[1]),"camp to lower road");
        Battle loaded=Battle.restore(fort.checkpoint());
        check(loaded!=null && loaded.startWave() && loaded.guards.size()==1,"lower post survives checkpoint");
        Battle.Guard guard=loaded.guards.get(0);
        check(Math.hypot(guard.rallyX-low[0],guard.rallyY-low[1])<.1,"guard starts at saved rally target");
        check(loaded.moveCamp(pad,high[0],high[1]) && loaded.guards.get(0)==guard &&
                Math.hypot(guard.rallyX-high[0],guard.rallyY-high[1])<.1,"redeploy the same unit to the upper road");
    }
    private static void testOvertaking() {
        Battle b=probe(0);
        Battle.Enemy heavy=new Battle.Enemy(2,2,200,39,b.stage);
        Battle.Enemy rider=new Battle.Enemy(1,5,200,77,b.stage);
        heavy.progress=60; rider.progress=30;
        b.enemies.add(heavy); b.enemies.add(rider);
        float min=Float.MAX_VALUE;
        for(int frame=0;frame<70;frame++) {
            b.update(FRAME);
            if(Math.abs(rider.progress-heavy.progress)<4)
                min=Math.min(min,(float)Math.hypot(rider.x-heavy.x,rider.y-heavy.y));
        }
        check(min>=13 && min<=15 && rider.progress>heavy.progress,
                "overtaking retains the rider pace and keeps two silhouettes visible");
    }
    private static void testLocalAid() {
        for(int i=0;i<4;i++)for(Battle.Mode mode:Battle.Mode.values()) {
            Battle b=new Battle(i,1,mode);
            String saved=b.checkpoint();
            check(!b.callAid() && saved.equals(b.checkpoint()),"no local aid before marching");
            check(b.aid==Battle.Aid.values()[i],"local order follows front");
            b.startWave();
            check(!b.aidReady() && !b.callAid() && !b.aidUsed,"never spend in gap between files");
            tick(b,1);
            int wallet=b.gold;
            check(b.aidReady() && b.callAid() && !b.callAid() && !b.aidReady(),"only once per wave");
            check(b.skillCooldown==0 && !b.guardsCalled && b.gold>=wallet,"no other order spent");
            check(hasEffect(b,Battle.Effect.AID+i),"distinct artwork for each aid");
            Battle retry=Battle.restore(saved);
            check(retry.aid==b.aid && !retry.aidUsed && retry.aidTime==0,"ready on retry");
            // Remove each new group to finish the wave without requiring towers.
            for(int frame=0;frame<4000 && b.phase==Battle.Phase.WAVE;frame++) {
                for(Battle.Enemy e:b.enemies)e.hp=0;
                b.update(FRAME);
            }
            check(!b.aidUsed && b.aidTime==0 && !b.aidReady(),"aid expires after wave");
            if(!b.showdown) {
                check(b.startWave(),"start next wave for local order");
                tick(b,1); check(b.callAid(),"renewed next wave");
            }
        }
        Battle rally=probe(0),normal=probe(0);
        for(Battle b:new Battle[]{rally,normal}) {
            b.hero.post(63,260);
            check(b.build(0,0),"archers to test horn");
            Battle.Enemy e=extra(b,0,0);e.progress=36;e.hp=600;
        }
        check(rally.callAid(),"horn");
        tick(rally,.56f);tick(normal,.56f);
        check(rally.hero.hits>normal.hero.hits && rally.enemies.get(0).hp<normal.enemies.get(0).hp-17,
                "horn affects both hero and tower");
        Battle gust=probe(1);
        Battle.Enemy boss=extra(gust,3,50);
        check(gust.charging(boss) && gust.callAid() && !gust.charging(boss),"wind stops charge");
        tick(gust,.5f);
        check(boss.progress>17 && boss.progress<19,"boss walks slowly");
        tick(gust,4.37f);
        check(gust.charging(boss) && gust.aidTime==0,"charge resumes after gust");
        Battle river=new Battle(2,0,Battle.Mode.PINCER,1);
        river.startWave();river.update(FRAME);river.enemies.clear();
        for(Battle.Road road:river.stage.roads)for(int k=0;k<=3;k++) {
            Battle.Enemy unit=new Battle.Enemy(k,6+k,800,0,road);
            unit.progress=k==1?22:151;
            river.enemies.add(unit);
        }
        river.update(FRAME);check(river.callAid(),"river surges down both roads");
        tick(river,.63f);
        for(int i=0;i<8;i++) {
            Battle.Enemy unit=river.enemies.get(i);
            float expected=unit.kind==1?0:unit.kind==3?115:73;
            check(Math.abs(unit.progress-expected)<.1f,"retreat over bend, limited by entry and rank");
            check(routeDistance(new float[]{unit.x,unit.y},unit.road.path)<10,
                    "each unit stays on its own road after going backward");
        }
        Battle fire=probe(3);
        Battle.Enemy light=extra(fire,0,0),chief=extra(fire,3,0),heavy=extra(fire,2,0),
                other=extra(fire,2,0),retired=extra(fire,2,0);
        chief.hp=65;heavy.hp=159;other.hp=140;retired.hp=199;retired.progress=fire.stage.pathLength;
        check(fire.callAid() && chief.hp==17 && heavy.hp==111 && other.hp==92 && light.hp==100 &&
                retired.hp==199,"fire picks a boss then two healthiest distinct legal targets");
    }

    private static void testOfficers() {
        Battle single=new Battle(0,0);
        check(single.ally==null && !single.orderHero(null,100,100) &&
                single.withCommanders(0,1)==null,"one officer on a single route");
        int count=Battle.HERO_NAMES.length;
        for(int front=0;front<4;front++)for(int lead=0;lead<count;lead++)for(int support=0;support<count;support++) {
            if(lead==support)continue;
            Battle b=new Battle(front,lead,Battle.Mode.PINCER,support);
            check(b.ally.type==support && b.hero.type==lead && b.hero.y<b.ally.y,"opposite starting lanes");
            check(b.build(3,0) && b.togglePriority(3),"save formation");
            check(!b.orderHero(single.hero,0,0) && !b.orderHero(b.ally,Float.NaN,55),"only own officers accept valid orders");
            check(b.orderHero(243,117) && b.orderHero(b.ally,210,320),"deploy both");
            tick(b,.6f);
            check(b.hero.moving() && b.ally.moving(),"independent movement");
            String data=b.checkpoint();
            Battle restored=Battle.restore(data);
            check(restored!=null && restored.ally.type==support && restored.heroType==lead &&
                    restored.checkpoint().equals(data),"save both in transit");
            Battle swap=b.withCommanders(support,lead);
            check(b.withCommanders(lead,lead)==null && b.withCommanders(lead,-1)==null,"no duplicates");
            check(swap.ally.type==lead && swap.heroType==support && swap.gold==b.gold &&
                    swap.towers[3].eliteFirst && swap.ally.targetY==320 &&
                    swap.withCommanders(lead,support).checkpoint().equals(data),"officer swap preserves both posts");
            String[] parts=data.split("\\|");
            int last=parts.length-1;
            parts[last]=Integer.toString(support);
            check(Battle.restore(String.join("|",parts))==null,"reject duplicate officer in save");
            parts[last]=Integer.toString(lead);
            String old=String.join("|",Arrays.copyOf(parts,last-1))+"|"+lead;
            Battle prior=Battle.restore(old.replaceFirst("SP3","SP2"));
            check(prior!=null && prior.heroType==lead && prior.ally.type==Battle.defaultAlly(lead)
                    && prior.towers[3].eliteFirst,"migrate one-officer SP2");
            parts[19]=parts[19].substring(0,parts[19].lastIndexOf(','));
            old=String.join("|",Arrays.copyOf(parts,last-1))+"|"+lead;
            prior=Battle.restore(old.replaceFirst("SP3","SP1"));
            check(prior!=null && prior.ally.type!=lead && prior.towers[3].eliteFirst,"migrate SP1");
            tick(b,4);
            check(b.hero.x==243 && b.hero.y==117 && b.ally.x==210 && b.ally.y==320,"two simultaneous posts");
            check(b.startWave() && b.withCommanders(lead,support)==null,"locked during the mission");
            plan(b);
            int ticks=0,attacks=0,skills=0;
            while(b.phase==Battle.Phase.WAVE || b.phase==Battle.Phase.PREP) {
                if(b.phase==Battle.Phase.PREP) {
                    check(b.hero.hits==0 && b.ally.hits==0,"each wave resets both talent counters");
                    b=Battle.restore(b.checkpoint());
                    check(b!=null && b.ally.type==support,"retain partner between waves");
                    b.startWave();
                }
                if(ticks%40==0)plan(b);
                Battle.Enemy first=null,lower=null;
                for(Battle.Enemy e:b.enemies) {
                    if(first==null || e.toGate()<first.toGate())first=e;
                    if(e.road==b.stage.roads[1] && (lower==null || e.toGate()<lower.toGate()))lower=e;
                }
                if(ticks%18==0 && first!=null) {
                    b.orderHero(first.x+20,first.y);
                    if(lower!=null)b.orderHero(b.ally,lower.x+18,lower.y);
                    if(first.progress>200 && !b.guardsCalled)b.rally(first.x+26,first.y);
                    if(b.enemies.size()>=5 || first.kind==3)b.cast(first.x,first.y);
                }
                int prev=b.ally.hits;
                b.update(1/30f);
                if(b.ally.hits!=prev && b.phase==Battle.Phase.WAVE) {
                    attacks++;
                    if(b.ally.hits==0) {
                        skills++;
                        if(support==Battle.DRUMMER)check(b.inspired(b.ally.x,b.ally.y),"buff centred on second officer");
                    }
                }
                if(++ticks>30*190)throw new AssertionError("paired battle did not end");
            }
            check(b.phase==Battle.Phase.WON && attacks>=4 && skills>0,
                    "two officers can finish front "+front+" with "+lead+" and "+support);
        }
    }
    private static void testOfficerPlacement() {
        float[] p=new float[2];
        for(int i=0;i<Battle.MAP_COUNT;i++) {
            Battle b=new Battle(i%4,1,Battle.Mode.values()[i/4]);
            b.gold=1000;
            for(int pad=0;pad<8;pad++) {
                float[] xy=b.stage.pads[pad];
                check(b.orderHero(xy[0],xy[1]) && b.build(pad,0),"build under an officer");
                check(Math.hypot(xy[0]-b.hero.targetX,xy[1]-b.hero.targetY)>=34,"tower keeps a clear base");
            }
            for(float[] xy:b.stage.pads) {
                b.resolvePost(b.hero,xy[0],xy[1],p);
                check(b.orderHero(xy[0],xy[1]) && b.hero.targetX==p[0] && b.hero.targetY==p[1],"flag predicts post");
                double d=Math.hypot(xy[0]-p[0],xy[1]-p[1]);
                check(d>=34 && d<=70.01,"overlap moves by less than one melee reach");
                if(b.ally!=null) {
                    check(b.orderHero(b.ally,p[0],p[1]),"two orders at a defended position");
                    check(Math.hypot(b.ally.targetX-p[0],b.ally.targetY-p[1])>33.99,"two officers remain visible");
                }
            }
            check(b.orderHero(32,274) && b.hero.targetX==32 && b.hero.targetY==274,"open ground remains precise");
        }
    }
    private static void testLastBreach() {
        for(Battle.Mode mode:Battle.Mode.values()) for(int front=0;front<4;front++)
            for(int lane=0;lane<(mode.paired()?2:1);lane++) for(int kind=0;kind<Battle.TROOP_TYPES;kind++) {
                Battle b=new Battle(front,0,mode);
                check(b.lastBreach().isEmpty(),"no false breach while preparing");
                b.lives=1;
                b.startWave();
                for(int side:new int[]{mode.paired()?1-lane:0,lane}) {
                    Battle.Enemy e=new Battle.Enemy(side==lane?kind:0,700+side,800,50,b.stage.roads[side]);
                    e.progress=e.road.pathLength;
                    b.enemies.add(e);
                }
                b.update(FRAME);
                check(b.phase==Battle.Phase.LOST && b.breachKind==kind && b.breachRoad==lane,
                        "same-frame breach preserves the gate breaker");
                String name=kind==3?b.stage.bossName:kind==Battle.VANGUARD?Battle.SPECIALISTS[front]:b.enemyName(kind);
                check(b.lastBreach().equals((mode.paired()?b.approach(lane)+" · ":"")+name),
                        "loss identifies the same unit and direction as the scout");
                check(!b.defenseTip().isEmpty(),"each breach has a counter");
            }
    }
    private static Battle lordProbe(int front) {
        Battle b=new Battle(front,0,Battle.Mode.SIEGE,Battle.WARDEN);
        b.wave=b.totalWaves-1;
        check(b.startWave(),"last siege wave");
        for(int i=0;i<900 && b.boss()==null;i++)b.update(FRAME);
        Battle.Enemy chief=b.boss();
        check(chief!=null && chief.maxHp==Battle.LORDS[front].health &&
                b.stage.bossName.equals(b.lord.title) && !b.stage.bossName.equals(Battle.STAGES[front].bossName),
                "unique siege lord and forecast");
        b.enemies.clear(); b.enemies.add(chief);
        return b;
    }
    private static void testLords() {
        Battle sun=lordProbe(0);
        Battle.Enemy general=sun.boss();
        check(!sun.counterWindow(general),"horn waits until a defender has a shot");
        sun.hero.post(general.x,general.y);
        check(sun.counterWindow(general) && !sun.aidUsed,"horn ready with mirrors in reach");
        for(int i=4;i>0;i--) {
            check(general.wards==i,"sun mirrors visible");
            general.damage(20);
            check(general.hp==general.maxHp && general.shieldFlash>0,"mirror catches exactly one blow");
        }
        general.damage(20);
        check(general.hp==general.maxHp-20 && !sun.counterWindow(general),"no permanent immunity");
        Battle ridge=lordProbe(1);
        Battle.Enemy cat=ridge.boss();
        check(ridge.charging(cat) && ridge.counterWindow(cat),"tiger enters running");
        cat.slow=.01f;
        check(!ridge.charging(cat),"slow stops the tiger");
        ridge.update(FRAME);
        check(ridge.charging(cat) && ridge.callAid() && !ridge.charging(cat),"local wind covers next charge too");
        check(!ridge.counterWindow(cat),"spent aid has no prompt");
        Battle river=lordProbe(2);
        Battle.Enemy sage=river.boss(), near=extra(river,2,0),far=extra(river,0,0);
        check(!river.counterWindow(sage),"no interruption needed for a healthy squad");
        near.hp=40; far.hp=40; far.progress=180;
        check(river.counterWindow(sage),"damaged escorts within the pulse");
        sage.hp-=80; sage.healing=.001f;
        river.update(FRAME);
        check(near.hp==54 && far.hp==40 && sage.hp==sage.maxHp-80 && !near.hastened,"heal only nearby troops");
        sage.healing=.001f; near.hp=98;
        check(river.callAid() && sage.healing==Battle.HEAL_PERIOD,"tide interrupts the preparation");
        river.update(FRAME);
        check(near.hp==98,"no interrupted pulse");
        sage.healing=.001f;
        for(int i=0;i<4;i++)river.update(FRAME);
        check(near.hp==100,"pulse cannot overheal");
        Battle last=lordProbe(3);
        Battle.Enemy leader=last.boss();
        check(!last.counterWindow(leader),"full boar does not warrant fire yet");
        leader.hp=leader.maxHp*.5f+48;
        check(last.counterWindow(leader),"the salvo itself can cross the threshold");
        Battle.Enemy escort=new Battle.Enemy(0,998,100,0,leader.road);
        last.enemies.add(escort);
        leader.hp=leader.maxHp*.5f;
        last.update(FRAME);
        check(last.charging(leader) && escort.hastened,"charge sweeps nearby troops along");
        check(last.callAid() && !last.charging(leader) && last.boarStunned(leader) && !last.counterWindow(leader),"fire stops the charge");
        float here=leader.progress;
        for(int i=0;i<120;i++)last.update(FRAME);
        check(here==leader.progress && !escort.hastened,"fire stops the whole flank bonus");
        for(int i=0;i<40;i++)last.update(FRAME);
        check(last.charging(leader) && leader.progress>here,"boar recovers");
    }
    private static void testSieges() {
        // Each formation must be viable using only information available while playing.
        int count=Battle.HERO_NAMES.length;
        for(int f=0;f<Battle.STAGES.length;f++) {
            Battle.Stage stage=Battle.RINGS[f];
            float[][] west=stage.roads[0].path,east=stage.roads[1].path;
            check(west[0][0]<45 && east[0][0]>915 && Arrays.equals(west[west.length-1],east[east.length-1]),
                    "both roads converge from opposite edges");
            check(west[west.length-1][0]==480 && stage.roads[1].pathLength>960,"central gate and full eastern road");
            for(int lead=0;lead<count;lead++)for(int support=0;support<count;support++) {
                if(lead==support)continue;
                Battle b=new Battle(f,lead,Battle.Mode.SIEGE,support);
                check(b.hero.x<480 && b.ally.x>480 && b.maxLives==3,"officers start on separate flanks");
                check(b.gateDamage()==0,"unbroken inner gate");
                b.lives=2; check(b.gateDamage()==1,"damaged inner gate");
                b.lives=1; check(b.gateDamage()==2,"last stand");
                b.lives=3;
                check(b.withCommanders(support,lead).withCommanders(lead,support).checkpoint().equals(b.checkpoint()),
                        "paired siege rearrangement");
                int ticks=0,orders=0;
                while(b.phase==Battle.Phase.PREP || b.phase==Battle.Phase.WAVE) {
                    if(b.phase==Battle.Phase.PREP) {
                        plan(b);
                        String checkpoint=b.checkpoint();
                        b=Battle.restore(checkpoint);
                        check(b!=null && b.stage==stage && b.heroType==lead && b.ally.type==support &&
                                b.checkpoint().equals(checkpoint),"save both posts, resources and wave");
                        check(b.nextBossRoad()==(b.wave==3?f%2:-1),"siege boss forecast");
                        check(b.startWave(),"open siege");
                    }
                    if(ticks%30==0) {
                        plan(b);
                        Battle.Enemy left=null,right=null;
                        for(Battle.Enemy e:b.enemies) {
                            if(e.road==stage.roads[0]) {
                                if(left==null || e.toGate()<left.toGate())left=e;
                            } else if(right==null || e.toGate()<right.toGate())right=e;
                        }
                        if(left!=null)b.orderHero(left.x+15,left.y);
                        if(right!=null)b.orderHero(b.ally,right.x-15,right.y);
                        Battle.Enemy first=left==null || right!=null && right.toGate()<left.toGate()?right:left;
                        if(first!=null && first.progress>170) {
                            if(!b.guardsCalled)b.rally(first.x,first.y);
                            if(first.progress>315 || first.kind==3)b.cast(first.x,first.y);
                            if(b.enemies.size()>=7 && b.callAid())orders++;
                        }
                    }
                    b.update(1/30f);
                    if(++ticks>30*205)throw new AssertionError("siege did not resolve");
                }
                check(orders>=1 && orders<=4 && b.phase==Battle.Phase.WON,
                        "siege "+f+" pair "+lead+"/"+support+" wave "+b.wave+" lives "+b.lives);
            }
        }
    }
    private static void testGuardians() {
        Battle c=new Battle(0,1);
        check(c.build(6,0) && c.sell(6) && c.postCount()==0,"free exploration before first wave");
        check(c.build(1,0) && c.build(3,1) && c.postCount()==2,"deploy two posts");
        check(c.startWave() && c.sell(3) && c.postCount()==2 && !c.newPost(3),"sold post remains used");
        check(c.newPost(6) && c.canEarnGuardian() && !c.earnedGuardian(),"not granted early");
        c.gold=300;
        check(c.build(3,2) && c.postCount()==2,"rebuild same site");
        check(c.build(6,0) && c.sell(6) && !c.canEarnGuardian(),"third occupied site disqualifies");
        check(!new Battle(0,0,true).canEarnGuardian(),"only story maps award crests");
        for(int f=0;f<4;f++)for(int hero=0;hero<Battle.HERO_NAMES.length;hero++) {
            Battle b=new Battle(f,hero);
            int ticks=0;
            while(b.phase==Battle.Phase.PREP || b.phase==Battle.Phase.WAVE) {
                if(b.phase==Battle.Phase.PREP || ticks%48==0) {
                    sally(b);
                    if(b.phase==Battle.Phase.PREP) {
                        String data=b.checkpoint();
                        if(b.wave>0) {
                            check(data.startsWith("SG5|"),"deployment history in checkpoint");
                            int end=data.lastIndexOf('|');
                            String corrupt=data.substring(0,data.lastIndexOf('|',end-1)+1)+"256"+data.substring(end);
                            check(Battle.restore(corrupt)==null,"invalid deployment mask");
                        }
                        b=Battle.restore(data);
                        check(b!=null && b.checkpoint().equals(data) && b.canEarnGuardian(),"history survives checkpoint");
                        check(b.startWave(),"guardian wave");
                    }
                }
                b.update(.05f);
                if(++ticks>7200)throw new AssertionError("two-post time limit");
                if(ticks%27!=0)continue;
                Battle.Enemy near=null;
                for(Battle.Enemy e:b.enemies)if(near==null || near.toGate()>e.toGate())near=e;
                if(near==null || near.progress<near.road.pathLength*.18f)continue;
                if(!b.guardsCalled)b.rally(near.x,near.y);
                if(near.progress>near.road.pathLength*.33f) {
                    b.orderHero(near.x+20,near.y);
                    if(b.enemies.size()>=6)b.callAid();
                    if(b.enemies.size()>=3 || near.kind==3)b.cast(near.x,near.y);
                }
            }
            check(b.earnedGuardian() && b.stars()==3,"two-post win "+f+"/"+hero+" integrity "+b.lives);
            b.lives--; check(!b.earnedGuardian() && b.stars()==3,"star and crest are independent");
        }
    }
    private static void sally(Battle b) {
        if(b.towers[1]==null && !b.build(1,0))return;
        if(b.towers[3]==null && !b.build(3,1))return;
        for(int tier=1;tier<3;tier++) {
            if(b.towers[1].level==tier && !b.upgrade(1))return;
            if(b.towers[3].level==tier && !b.upgrade(3))return;
        }
    }
    private static void testEscortSpace() {
        // Sample the short turns on each front with every post occupied. Even a mounted
        // commander should not sit on top of the ox or run across it on a reversal.
        for(int f=0;f<Battle.STAGES.length;f++)for(int layout=0;layout<3;layout++) {
            Battle b=new Battle(f,1,Battle.Mode.CONVOY);
            b.gold=999;
            for(int i=0;i<b.towers.length;i++)if(layout==2 || layout==1 && i%2==0)
                check(b.build(i,i%5),"escort footprint");
            b.toggleEscort();
            tick(b,6);
            int together=0,frames=0;
            Battle.Wagon cart=b.wagon;
            while(!cart.arrived) {
                cart.move(b);
                b.update(1/60f);
                float x=cart.x-b.hero.x,y=cart.y-b.hero.y;
                check(x*x+y*y>=34*34 && cart.covered(b),"visible escort on map "+f);
                if(x*x+y*y<48*48)together++;
                if(++frames>4000)throw new AssertionError("cart stalled");
            }
            check(together*50<frames,"rider clears wagon on bends");
        }
    }
    private static void testStories() {
        testEscortSpace();
        Battle c=new Battle(0,1,Battle.Mode.CONVOY);
        Battle.Wagon w=c.wagon;
        check(w.cargo==3 && !w.following && !w.arrived && w.delivered==0,"new wagon");
        check(c.toggleEscort() && w.following && c.withCommanders(0,-1).wagon.following,"swap keeps escort");
        String saved=c.checkpoint();
        check(saved.startsWith("SC1|") && saved.equals(Battle.restore(saved).checkpoint()),"cart round trip");
        check(Battle.restore(saved.replace("|0,1|","|1,1|"))==null &&
                Battle.restore(saved.replace("|0,1|","|0,2|"))==null,"reject invented cargo or escort switch");
        check(c.orderHero(915,410) && !w.following && !w.covered(c),"explicit movement releases escort");
        c.hero.x=915; c.hero.y=410;
        Battle.Enemy thief=extra(c,0,0);
        for(int j=0;j<60;j++) { thief.x=w.x; thief.y=w.y; w.move(c); }
        check(w.threatened && w.exposed>.95f && w.cargo==3,"warning gives time to respond");
        Battle.Guard guard=new Battle.Guard(w.x,w.y,w.x,w.y);
        c.guards.add(guard);
        for(int j=0;j<35;j++) { thief.x=w.x; thief.y=w.y; w.move(c); }
        check(w.cargo==3 && w.exposed==0 && !w.threatened && w.covered(c),"rally rescues shipment");
        guard.life=0;
        for(int j=0;j<72;j++) { thief.x=w.x; thief.y=w.y; w.move(c); }
        check(w.cargo==2 && c.lives==4 && hasEffect(c,Battle.Effect.SPILL),"one bale lost, gate unaffected");
        int cash=c.gold;
        w.arrive(c);w.arrive(c);
        check(!c.toggleEscort() && w.delivered==2 && c.gold==cash+20 && !w.threatened,"arrival credited once");
        check(c.startWave(),"start finishing probe");
        // Play through the last transport with a live gate but no cargo.
        c=new Battle(0,0,Battle.Mode.CONVOY);
        while(c.phase==Battle.Phase.PREP || c.phase==Battle.Phase.WAVE) {
            if(c.phase==Battle.Phase.PREP) {
                plan(c); c.wagon.cargo=0;
                check(c.startWave(),"empty wagon");
            }
            for(Battle.Enemy e:c.enemies)e.hp=0;
            c.update(FRAME);
        }
        check(c.cargoLost() && c.lives==4 && !c.toggleEscort() && c.defenseTip().contains("수레"),
                "cargo loss even with intact gate");
        Battle n=new Battle(0,0,Battle.Mode.NIGHT,1);
        check(!n.toggleEscort() && n.wagon==null && n.lit(n.hero.x,n.hero.y) && n.lit(n.ally.x,n.ally.y),
                "both lamps active");
        check(n.build(0,0),"lamp probe");
        Battle.Tower tower=n.towers[0];
        n.hero.x=n.hero.targetX=n.ally.x=n.ally.targetX=tower.x;
        n.hero.y=n.hero.targetY=n.ally.y=n.ally.targetY=tower.y;
        check(Math.abs(n.attackRate(tower.x,tower.y)-1.55f)<.001,"light bonus applies once even when overlapping");
        n.hero.x=n.hero.targetX=n.ally.x=n.ally.targetX=tower.x+Battle.LAMP_RADIUS+1;
        n.update(.2f);
        check(!n.lit(tower.x,tower.y) && n.attackRate(tower.x,tower.y)==1,"bonus moves with officers");
        Battle plain=new Battle(0,0,Battle.Mode.PINCER,1);
        check(!plain.lit(plain.hero.x,plain.hero.y) && !plain.toggleEscort(),"no side powers in main campaign");
        for(int f=0;f<Battle.STAGES.length;f++)for(int lead=0;lead<Battle.HERO_NAMES.length;lead++) {
            for(int support=-1;support<Battle.HERO_NAMES.length;support++) {
                if(lead==support)continue;
                boolean convoy=support<0;
                Battle b=convoy?new Battle(f,lead,Battle.Mode.CONVOY):new Battle(f,lead,Battle.Mode.NIGHT,support);
                if(convoy)check(b.toggleEscort(),"start escort");
                int ticks=0;
                while(b.phase==Battle.Phase.PREP || b.phase==Battle.Phase.WAVE) {
                    if(b.phase==Battle.Phase.PREP) {
                        plan(b);
                        String data=b.checkpoint();
                        b=Battle.restore(data);
                        check(b!=null && data.equals(b.checkpoint()),"side campaign resources and posts");
                        if(convoy) {
                            check(b.wagon.following && b.wagon.delivered==3*b.wave,"full delivery on escort");
                            tick(b,5);
                        }
                        check(b.startWave(),"launch side wave");
                    }
                    if(ticks%30==0) {
                        plan(b);
                        Battle.Enemy near=null;
                        for(Battle.Enemy e:b.enemies)if(near==null || near.toGate()>e.toGate())near=e;
                        if(near!=null && near.progress>165) {
                            if(!b.guardsCalled)b.rally(near.x,near.y);
                            if(near.progress>310 || near.kind==3)b.cast(near.x,near.y);
                            if(b.enemies.size()>=7)b.callAid();
                        }
                    }
                    b.update(1/30f);
                    if(++ticks>30*245)throw new AssertionError("side wave timeout");
                }
                check(b.phase==Battle.Phase.WON && (!convoy || b.wagon.delivered==9),
                        "side "+f+" pair "+lead+"/"+support+" wave "+b.wave+" lives "+b.lives);
            }
        }
    }

    private static void testThunder() {
        for(int level=1;level<=4;level++) {
            Battle b=new Battle(0,0,Battle.Mode.PINCER,2);
            b.startWave(); b.update(FRAME); b.enemies.clear();
            b.gold=420;
            check(b.build(0,Battle.THUNDER),"lightning altar");
            if(level>=2)check(b.upgrade(0),"upgraded lightning");
            if(level>=3)check(b.upgrade(0),"royal lightning");
            if(level==4)check(b.switchTactic(0),"focus on one target");
            Battle.Enemy[] enemies=new Battle.Enemy[6];
            for(int i=0;i<enemies.length;i++) {
                boolean farBank=i==2 || i==3;
                Battle.Enemy e=new Battle.Enemy(0,101+i,200,0,b.stage.roads[farBank?1:0]);
                enemies[i]=e;
                e.progress=new float[]{221,211,222,204,174,0}[i];
                b.enemies.add(e);
            }
            b.update(FRAME);
            Battle.Tower t=b.towers[0];
            int hits=0;
            for(Battle.Enemy e:enemies) if(e.hp<e.maxHp)hits++;
            check(hits==(level==4?1:level+1),"distinct hits by tier "+level+" got "+hits);
            check(Math.abs(enemies[0].hp-(200-t.power()))<.01f,"first hit uses displayed power");
            check(enemies[5].hp==200,"no jump outside radius");
            if(level==4) {
                check(hasEffect(b,Battle.Effect.THUNDERBOLT) && !hasEffect(b,Battle.Effect.LINK),
                        "focused bolt cannot chain");
                check(Math.abs(t.power()-2*Battle.attackPower(Battle.THUNDER,3))<.001f,"focused double damage");
            } else {
                check(hasEffect(b,Battle.Effect.SPARK) && hasEffect(b,Battle.Effect.LINK),"lightning visible");
                check(Math.abs(enemies[2].hp-(200-t.power()*.76f))<.01f,"jump to opposite road before closer ally");
                if(level==1)check(enemies[1].hp==200,"no second jump yet");
            }
            b.enemies.clear();
            Battle.Enemy single=new Battle.Enemy(0,130,200,0,b.stage.roads[0]);
            single.progress=166;
            b.enemies.add(single);
            for(int i=0;i<89 && single.hp==single.maxHp;i++)b.update(FRAME);
            check(Math.abs(single.hp-200+t.power())<.01f,"no repeated hits on a single troop");
        }
    }
    private static void testTactics() {
        for(int type=0;type<Battle.TOWER_NAMES.length;type++) {
            Battle b=new Battle(3,1,Battle.Mode.SHOWDOWN);
            int initial=b.gold;
            check(!b.switchTactic(-1) && !b.switchTactic(0) && !b.switchTactic(8),"empty stance");
            check(b.build(0,type) && !b.switchTactic(0) && b.upgrade(0) && !b.switchTactic(0),
                    "a rank below three cannot change tactics");
            check(b.upgrade(0),"reach final rank");
            if(type!=Battle.CAMP) check(b.togglePriority(0),"switch independently from targeting");
            int spent=b.sellValue(0),stores=b.gold;
            String legacy=b.checkpoint();
            check(b.switchTactic(0) && stores==b.gold && b.sellValue(0)==spent && !b.upgrade(0),
                    "free stance switch, no new investment");
            Battle.Tower t=b.towers[0];
            check(t.alternate && !t.nextTactic().equals(t.tactic()) && !t.nextHint().isEmpty(),"named stance");
            String changed=b.checkpoint();
            Battle copy=Battle.restore(changed);
            check(changed.startsWith("SD2|") && copy!=null && copy.towers[0].alternate &&
                    copy.towers[0].eliteFirst==t.eliteFirst && changed.equals(copy.checkpoint()),
                    "stance, priority and position survive restore");
            check(copy.withCommander(2).towers[0].alternate,"preserve during hero swap");
            check(copy.switchTactic(0) && legacy.equals(copy.checkpoint()),"back to default without side effects");
            check(copy.sell(0) && copy.gold==initial,"tactics cannot generate money");
            String[] fields=changed.split("\\|");
            fields[16]=fields[16].replaceFirst(",3,",",2,");
            check(Battle.restore(String.join("|",fields))==null,"invalid stance on tier two rejected");
            fields=changed.split("\\|");
            fields[16]=fields[16].replaceFirst(",1$",",2");
            check(Battle.restore(String.join("|",fields))==null,"unknown stance rejected");
        }
        for(Battle.Mode mode:Battle.Mode.values()) {
            Battle b=new Battle(3,0,mode);
            if(mode==Battle.Mode.CAMPAIGN) {
                check(b.startWave(),"prepare earned stores");
                // One completed wave with a valid kill count and income.
                b.phase=Battle.Phase.PREP; b.kills=9; b.gold=218;
            }
            check(b.build(0,0) && b.upgrade(0) && b.upgrade(0) && b.switchTactic(0),"stance in "+mode);
            String data=b.checkpoint();
            Battle copy=Battle.restore(data);
            check(copy!=null && copy.mode==mode && copy.towers[0].alternate && data.equals(copy.checkpoint()),
                    "all slot versions accept alternate tactics");
        }
        for(int type=0;type<3;type++) {
            Battle b=probe(0);
            b.gold=450;
            check(b.build(0,type) && b.upgrade(0) && b.upgrade(0) && b.switchTactic(0),"alternate tower "+type);
            Battle.Enemy first=new Battle.Enemy(0,800,200,10,b.stage), other=extra(b,0,10);
            b.enemies.add(first);
            first.progress=148; other.progress=130;
            b.update(FRAME);
            float expected=Battle.attackPower(type,3)*(type==0?1.5f:type==1?1.8f:1);
            check(Math.abs(first.maxHp-first.hp-expected)<.001f && other.hp==100 && other.slow==0,
                    "alternate hits only the priority target");
            check(hasEffect(b,Battle.Effect.ALTERNATE+type),"alternate effect "+type);
            float hp=first.hp, at=first.progress;
            check(b.switchTactic(0) && b.switchTactic(0),"change while firing");
            tick(b,.3f);
            check(first.hp==hp && other.hp==100,"rapid switching never bypasses a reload");
            check((first.progress==at)==(type==2),"only the ice post freezes a target");
            if(type==2) { tick(b,.4f); check(first.progress>at && first.slow>0,"ice leaves residual slow"); }
        }
        Battle camp=probe(0);
        camp.gold=450;
        check(camp.build(0,Battle.CAMP) && camp.upgrade(0) && camp.upgrade(0) && camp.switchTactic(0),
                "shielded deployment");
        camp.update(FRAME);
        Battle.Guard guard=camp.guards.get(2);
        guard.x=guard.rallyX; guard.y=guard.rallyY;
        Battle.Enemy recruit=extra(camp,0,0);
        recruit.progress=144;
        float before=guard.life;
        camp.update(FRAME);
        check(recruit.hp<100 && Math.abs(100-recruit.hp-.5f*Battle.attackPower(Battle.CAMP,3))<.001f &&
                Math.abs(before-guard.life-.85f*FRAME)<.001f,"shield trades half damage for half attrition");
        float after=guard.life;
        check(camp.switchTactic(0) && camp.guards.size()==3 && guard.life==after,
                "changing guard stance preserves units, rally and health");
        camp.update(FRAME);
        check(Math.abs(after-guard.life-1.7f*FRAME)<.001f,"ordinary guard attrition resumes");
    }
    private static void testNewArrivals() {
        for(int f=0;f<4;f++) {
            Battle normal=new Battle(f),raids=new Battle(f,0,Battle.Mode.PINCER);
            check(normal.firstAppearance(Battle.ADEPT,1)==4 &&
                    raids.firstAppearance(Battle.BEAST,1)==1,"bestiary fallback "+f);
            check(normal.firstAppearance(Battle.BEAST,1)==-1,"no wild scouts in main column");
            for(int k=0;k<Battle.TROOP_TYPES;k++) {
                check(!raids.enemyName(k).isEmpty(),"all troop labels");
                if(k!=3)check(raids.scoutTip(k).split("\n").length==2,"two-line scout report");
            }
        }
        Battle b=probe(0);
        b.shortcuts(new Battle.Lineup("87654"));
        check(b.counter(1).contains("가시목") && b.counter(2).contains("불새단"),"use current lineup");
        Battle.Enemy bell=extra(b,Battle.ADEPT,0);
        bell.progress=135; b.update(FRAME);
        b.towers[0]=new Battle.Tower(0,bell.x+16,bell.y);
        b.towers[1]=new Battle.Tower(0,bell.x+86,bell.y);
        bell.ritual=0; b.update(FRAME);
        check(b.towers[0].stunned>.8f && b.towers[1].stunned==0 && b.towers[0].flash==0 &&
                b.towers[1].flash>0,"bell blocks only nearest tower");
        bell.muted=2;bell.ritual=0; tick(b,1);
        check(b.towers[0].stunned==0 && bell.ritual==0,"seal interrupts bell");
        Battle.Enemy fox=extra(b,Battle.BEAST,0);
        check(!b.charging(fox),"healthy fox");
        fox.hp=45;check(b.charging(fox),"wounded fox");
        fox.slow=.4f;check(!b.charging(fox),"fox interrupted");
        b=probe(1);
        Battle.Enemy runner=extra(b,Battle.ADEPT,0);
        runner.progress=70;runner.ritual=0;runner.slow=.08f;
        b.update(FRAME);
        check(runner.progress==70,"no jump in a slow zone");
        tick(b,.12f);
        check(runner.progress==115,"leap along the road");
        runner.progress=runner.road.pathLength-50;runner.ritual=0;b.update(FRAME);
        check(runner.toGate()>=49,"no leap over gate");
        Battle.Enemy bird=extra(b,Battle.BEAST,0);
        bird.progress=200;b.update(FRAME);
        Battle.Guard g=new Battle.Guard(bird.x,bird.y,bird.x,bird.y);
        b.guards.add(g);b.update(FRAME);
        check(b.flying(bird) && g.opponent==0,"magpie clears the guard");
        bird.slow=.5f;b.update(FRAME);
        check(!b.flying(bird) && g.opponent==bird.id,"guard stops grounded magpie");
        b=probe(2);
        Battle.Enemy pearl=extra(b,Battle.ADEPT,0),patient=extra(b,1,0);
        patient.hp=80;pearl.ritual=0; b.update(FRAME);
        check(patient.wards==1 && patient.hp==80,"pearl gives defense");
        pearl.ritual=0;b.update(FRAME);
        check(patient.wards==1,"pearl cannot stack");
        patient.damage(15);check(patient.wards==0 && patient.hp==80,"ward absorbs next hit");
        Battle.Enemy turtle=extra(b,Battle.BEAST,0);
        turtle.ritual=0; b.update(FRAME);
        check(turtle.wards==1 && turtle.ritual==3,"shell cooldown");
        b=probe(3);
        Battle.Enemy torch=extra(b,Battle.ADEPT,0);
        b.towers[0]=new Battle.Tower(0,torch.x+25,torch.y);
        b.update(FRAME);
        check(b.towers[0].dim,"nearby lamp dims tower");
        torch.muted=1;b.update(FRAME);
        check(!b.towers[0].dim,"dark aura breaks on silence");
        Battle.Enemy boar=extra(b,Battle.BEAST,0);
        check(!b.charging(boar),"boar starts slowly");
        boar.age=4;check(b.charging(boar),"boar accelerates");
        boar.slow=1;check(!b.charging(boar),"boar slowed");
    }
    private static void testSpecialists() {
        final int specialist=Battle.VANGUARD;
        Battle south=probe(0);
        Battle.Enemy banner=extra(south,specialist,0),near=extra(south,2,0),
                far=extra(south,0,0),boss=extra(south,3,0);
        banner.progress=112; near.progress=146; far.progress=305; boss.progress=120;
        south.update(FRAME);
        check(south.standardRaised(banner) && near.sheltered && !far.sheltered &&
                !boss.sheltered && !banner.sheltered,"banner helps ordinary troops only within the aura");
        near.damage(10);
        check(Math.abs(near.hp-92.7f)<.001f,"banner reduces incoming damage");
        check(south.cast(banner.x,banner.y),"stun standard bearer");
        south.update(FRAME);
        check(banner.hp>0 && !south.standardRaised(banner) && !near.sheltered,
                "pinning the living standard bearer removes the aura");
        tick(south,1);
        check(near.sheltered,"living standard bearer raises the standard again");
        near.progress=340; south.update(FRAME);
        check(!near.sheltered,"leaving the aura removes protection");

        Battle ridge=probe(1);
        Battle.Enemy runner=extra(ridge,specialist,60);
        ridge.update(FRAME);
        check(ridge.charging(runner) && runner.progress>1.5f,"courier opens with a burst");
        runner.slow=.6f;
        float distance=runner.progress;
        ridge.update(FRAME);
        check(!ridge.charging(runner) && runner.progress-distance<.6f,"chains interrupt the courier burst");
        runner.slow=0; runner.age=2;
        check(!ridge.charging(runner),"courier rests between bursts");
        runner.age=3.7f;
        check(ridge.charging(runner),"courier burst repeats");

        Battle river=probe(2);
        Battle.Enemy medic=extra(river,specialist,0),injured=extra(river,2,0),
                second=extra(river,0,0),lost=extra(river,1,0),chief=extra(river,3,0);
        medic.progress=injured.progress=second.progress=lost.progress=chief.progress=128;
        medic.healing=0; injured.hp=30; second.hp=92; lost.hp=0; chief.hp=9;
        river.update(FRAME);
        check(injured.hp==47 && second.hp==92 && lost.hp==0 && chief.hp==9,
                "healer chooses a single wounded regular and cannot revive or heal a chief");
        check(medic.healing>2 && river.effects.stream().anyMatch(e->e.type==20),
                "healing starts a cooldown and draws a visible link");
        river.update(FRAME);
        check(injured.hp==47,"healing cannot repeat on consecutive steps");
        injured.progress=340; medic.healing=0; river.update(FRAME);
        check(second.hp==second.maxHp && injured.hp==47,"healing is capped and range-limited");

        Battle north=probe(3);
        Battle.Enemy shield=extra(north,specialist,0);
        shield.wards=2;
        shield.damage(100); shield.damage(10);
        check(shield.wards==0 && shield.hp==shield.maxHp && shield.shieldFlash>0,
                "each ward absorbs exactly one hit and signals its loss");
        shield.damage(30);
        check(shield.hp==70,"unshielded specialist takes normal damage");
        targetProbe(0,true,1,new float[][]{{2,20},{specialist,35}});
        targetProbe(0,true,2,new float[][]{{2,20},{specialist,35},{3,38}});
        targetProbe(0,false,0,new float[][]{{2,20},{specialist,35},{3,38}});
    }
    private static void testImpactTiming() {
        Battle b=new Battle(3,1,true);
        for(int type:new int[]{0,1,2,6,16,21,22,23,27}) {
            Battle.Enemy runner=new Battle.Enemy(1,2,120,68,b.stage);
            Battle.Effect shot=new Battle.Effect(type,80,76,runner.x,runner.y,.4f).follow(runner);
            float contact=shot.flightTime();
            check(contact>0 && contact<shot.maxLife,"motion has flight and impact frames");
            runner.x+=6; runner.y-=2;
            shot.advance(contact*.7f);
            check(shot.toX==runner.x && shot.toY==runner.y && shot.flightTime()==contact,"lead moving unit up to contact");
            runner.x+=3;
            shot.advance(contact*.4f);
            float x=shot.toX;
            runner.x+=7;
            shot.advance(.01f);
            check(shot.toX==x && runner.hp==runner.maxHp,"impact stays in place and never deals damage twice");
        }
        b.startWave(); tick(b,1);
        Battle.Enemy victim=b.enemies.get(0);
        victim.hp=1;
        check(b.callAid() && victim.hp<=0 && b.kills==1,"fire resolves immediately");
        Battle.Effect fall=null;
        for(Battle.Effect effect:b.effects)if(effect.fallen==victim)fall=effect;
        check(fall!=null && fall.fallProgress()<0,"sprite remains until its hit arrives");
        b.phase=Battle.Phase.WON;
        float time=b.time;
        int wallet=b.gold;
        b.advanceEffects(-1);
        check(fall.maxLife==fall.life,"ignore reversed display clock");
        b.advanceEffects(fall.impactDelay+.01f);
        check(fall.fallProgress()>0 && fall.fallProgress()<1,"show recoil at contact");
        b.advanceEffects(.75f);
        check(b.effects.isEmpty() && b.kills==1 && wallet==b.gold && time==b.time,"final effects never advance battle");
    }
    private static void testLineup() {
        for(String damaged:new String[] {null,"","5","123","012340","12331","/1234","01x67","가6759"}) {
            check(new Battle.Lineup(damaged).code().equals("01234"),"safe fallback for "+damaged);
        }
        Battle.Lineup deck=new Battle.Lineup("97254");
        check(!deck.put(1,7) && !deck.put(5,0) && !deck.put(0,-1) && !deck.put(0,10),"invalid movement");
        check(deck.put(1,5) && deck.code().equals("95274"),"swap, no duplicates");
        check(deck.put(2,3) && deck.code().equals("95374") && deck.slot(2)<0,"replace");
        int affordable=Integer.MAX_VALUE;
        for(int i=0;i<Battle.QUICK_COUNT;i++)affordable=Math.min(affordable,Battle.BUILD_COST[deck.get(i)]);
        Battle b=new Battle(0);
        check(b.build(3,0),"old tower on a saved field");
        String before=b.checkpoint();
        b.shortcuts(deck);
        check(before.equals(b.checkpoint()) && b.towers[3].type==0,"changing shortcuts leaves a built tower intact");
        b.gold=affordable-1;
        check(!b.canAffordSite(),"gray plus with no affordable shortcut");
        b.gold++; check(b.canAffordSite(),"light plus when an equipped tower is affordable");
        for(Battle.Mode mode:Battle.Mode.values())for(int field=0;field<4;field++) {
            deck=Battle.Lineup.suggested(field,mode);
            int lowest=999;
            for(int i=0;i<Battle.QUICK_COUNT;i++) {
                check(deck.slot(deck.get(i))==i,"find each suggested site");
                for(int j=0;j<i;j++)lowest=Math.min(lowest,Battle.BUILD_COST[deck.get(i)]+Battle.BUILD_COST[deck.get(j)]);
            }
            Battle live=new Battle(field,1,mode);
            live.equip(Battle.Signal.BIRD);
            if(live.wagon!=null)check(live.toggleEscort(),"protect escort intent");
            String record=live.checkpoint();
            int money=live.gold;
            check(lowest<=money && live.emptyOpening(),"two affordable structures for every recommendation");
            Battle proposed=live.opening(deck);
            check(proposed!=null && proposed!=live && money==live.gold && record.equals(live.checkpoint()),
                    "view does not buy on the live board");
            int beforeCount=proposed.postCount();
            check(beforeCount>=2 && beforeCount<=Battle.QUICK_COUNT &&
                    (mode!=Battle.Mode.CAMPAIGN || beforeCount==2),"initial pair or short column");
            check(proposed.signal()==Battle.Signal.BIRD && (proposed.wagon==null || proposed.wagon.following),
                    "keep equipped order and cart");
            for(int i=0;i<beforeCount;i++) {
                int pad=Battle.OPENING_PADS[i];
                check(proposed.towers[pad].type==deck.get(i),"bill in construction order");
                money-=Battle.BUILD_COST[deck.get(i)];
            }
            String snapshot=proposed.checkpoint();
            check(money==proposed.gold && Battle.restore(snapshot).checkpoint().equals(snapshot) &&
                    proposed.opening(deck)==null && proposed.checkpoint().equals(snapshot),"one batch, exact price");
            for(int i=0;i<beforeCount;i++)check(proposed.sell(Battle.OPENING_PADS[i]),"refund");
            check(proposed.gold==live.gold && proposed.emptyOpening(),"full amount before first wave");
            check(live.startWave() && live.opening(deck)==null,"never place a plan when battle has begun");
        }
        for(int type=0;type<Battle.TOWER_NAMES.length;type++)for(int facet=0;facet<3;facet++) {
            Battle demo=Battle.practice(type,facet);
            check(demo.towers[0].type==type && demo.towers[0].alternate==(facet==2),"practice choice");
            tick(demo,3.4f);
            check(demo.checkpoint()==null && demo.phase==Battle.Phase.WAVE && demo.kills==0 &&
                    demo.enemies.size()==3 && demo.enemies.get(0).hp<350,"working practice scene "+type+" "+facet);
        }
    }
    // Regression for the player-facing recommendations. The route order is fixed, and no hero
    // moves, earned guardians, hand-picked targets, donated money or edited combat values are used.
    private static void testSuggestedOpenings() {
        int[] pads={1,3,4,5,6,0,2,7};
        for(Battle.Mode mode:Battle.Mode.values())for(int front=0;front<4;front++)
            for(int hero=0;hero<Battle.HERO_NAMES.length;hero++) {
                Battle b=new Battle(front,hero,mode);
                Battle.Lineup deck=Battle.Lineup.suggested(front,mode);
                if(b.wagon!=null)b.toggleEscort();
                b=b.opening(deck);
                for(int t=0;t<30*240 && (b.phase==Battle.Phase.PREP || b.phase==Battle.Phase.WAVE);t++) {
                    if(b.phase==Battle.Phase.PREP || t%30==0) {
                        for(int i=0;i<pads.length;i++) {
                            int pad=pads[i];
                            if(b.towers[pad]==null && !b.build(pad,deck.get(i%Battle.QUICK_COUNT)))break;
                        }
                        for(int lv=1;lv<3;lv++)for(int pad:pads)
                            if(b.towers[pad]!=null && b.towers[pad].level==lv)b.upgrade(pad);
                    }
                    if(b.phase==Battle.Phase.PREP)check(b.startWave(),"recommendation starts wave");
                    if(t%30==0) {
                        Battle.Enemy first=null;
                        for(Battle.Enemy e:b.enemies)if(first==null || first.toGate()>e.toGate())first=e;
                        if(first!=null && first.progress>160) {
                            if(!b.guardsCalled)b.rally(first.x,first.y);
                            if(first.progress>300 || first.kind==3)b.cast(first.x,first.y);
                            if(b.enemies.size()>=6)b.callAid();
                        }
                    }
                    b.update(1/30f);
                }
                check(b.phase==Battle.Phase.WON,"recommended "+mode+" "+front+" hero "+hero);
            }
    }
    private static Battle shrineBattle(int type,int level,boolean alt) {
        Battle b=probe(0);
        b.hero.post(28,445);
        b.gold=1000;
        check(b.build(7,type),"shrine at gate");
        for(int i=1;i<level;i++)check(b.upgrade(7),"upgrade shrine");
        if(alt)check(b.switchTactic(7),"change stance");
        for(int i=0;i<4;i++) {
            Battle.Enemy e=extra(b,0,0);
            e.progress=b.stage.pathLength-64-i*14;
        }
        return b;
    }
    private static void testShrines() {
        for(int type=Battle.EMBER;type<=Battle.RESONANCE;type++) {
            Battle b=shrineBattle(type,3,false);
            Battle.Tower t=b.towers[7];
            Battle.Enemy target=b.enemies.get(0),near=b.enemies.get(1),second=b.enemies.get(2),far=b.enemies.get(3);
            b.update(FRAME);
            check(hasEffect(b,Battle.Effect.FIREBIRD+type-Battle.EMBER),"projectile "+type);
            check(Math.abs(target.hp-(100-t.power()))<.001f,"primary damage "+type);
            Battle next=shrineBattle(type,3,true);
            Battle.Enemy lead=next.enemies.get(0);
            next.update(FRAME);
            if(type==Battle.EMBER) {
                check(target.burns==3 && near.burns==3 && second.burns==3 && far.burns==0,"two closest catch fire");
                check(lead.burns==3 && next.enemies.get(1).burns==0 &&
                        Math.abs(lead.burnPower-target.burnPower*2)<.01f,"intense single flame");
                float hp=target.hp,power=target.burnPower;
                b.sell(7);tick(b,1.2f);
                check(target.burns==0 && Math.abs(target.hp-hp+3*power)<.01f,"three exact ticks even after sale");
            } else if(type==Battle.BREEZE) {
                float old=target.progress;
                tick(b,.56f);tick(next,.56f);
                check(Math.abs(old-target.progress-36)<.01f && Math.abs(old-lead.progress-70)<.01f,"knockback distances");
                check(near.progress<old-14 && second.progress<old-28 && far.progress==old-42,"two secondary pushes");
                check(next.enemies.get(1).progress==old-14 && lead.gustRest>0,"single target and rest");
            } else if(type==Battle.LUNAR) {
                check(target.marked>0 && near.marked>0 && second.marked>0 && far.marked==0,"lunar area mark");
                check(lead.marked>0 && next.enemies.get(1).marked==0,"one mark");
                lead.hp=300;
                tick(next,1.06f);
                check(lead.marked==0 && Math.abs(300-lead.hp-2.6f*t.power())<.02f,"consume one mark");
            } else if(type==Battle.BRIAR) {
                check(b.patches.size()==1 && next.patches.isEmpty() && lead.rooted>1,"patch or root");
                tick(b,.52f);
                check(near.hp<100 && near.slow>0 && far.slow>0,"vines pulse to entrants");
                check(b.switchTactic(7) && b.patches.isEmpty(),"switch retires active vines");
                b=shrineBattle(type,1,false);
                b.update(FRAME);
                check(b.sell(7) && b.patches.isEmpty(),"sale retires vines");
            } else {
                check(b.rhythm(t.x,t.y,t)==0 && b.rhythm(t.x,t.y,null)==36,"no self boost");
                b.towers[1]=new Battle.Tower(Battle.RESONANCE,t.x-5,t.y-5);
                check(b.rhythm(t.x,t.y,null)==36 && b.rhythm(t.x,t.y,t)==18,"only strongest nearby drum");
                check(next.rhythm(t.x,t.y,null)==0 && next.enemies.get(1).hp<100 && near.hp==100,"trade aura for shock");
                check(b.switchTactic(7) && b.rhythm(t.x,t.y,null)==18,"switch updates aura");
                check(b.rhythm(1,1,null)==0,"bounded aura");
            }
            Battle shield=shrineBattle(type,1,false);
            Battle.Enemy ward=shield.enemies.get(0); ward.wards=2;
            shield.update(FRAME);
            check(ward.hp==100 && ward.wards==1 && ward.marked==0 && ward.burns==0 && ward.rooted==0 &&
                    ward.gustRest==0,"one ward absorbs initial hit "+type);
        }
        Battle pair=shrineBattle(Battle.BRIAR,3,false);
        pair.towers[0]=new Battle.Tower(Battle.BRIAR,pair.towers[7].x+6,pair.towers[7].y);
        pair.update(FRAME);
        Battle.Enemy rear=pair.enemies.get(1);
        tick(pair,.5f);
        check(pair.patches.size()==2 && Math.abs(100-rear.hp-pair.towers[7].power()*.32f)<.001f,"one strongest patch per tick");
        for(Battle.Enemy e:pair.enemies)e.hp=0;
        pair.lives=0;pair.update(FRAME);
        check(pair.phase==Battle.Phase.LOST && pair.patches.isEmpty(),"no patches over results");
    }

    public static void main(String[] args) {
        testLineup();
        testSuggestedOpenings();
        testShrines();
        testBriefings();
        testCampaignPressure();
        testDrill();
        testSideHeroes();
        testBudgetIndicators();
        testGrainReceipts();
        testGuardians();
        testStories();
        testImpactTiming();
        testLocalAid();
        testOfficers();
        testOfficerPlacement();
        testLords();
        testLastBreach();
        testSieges();
        testTactics();
        testSpecialists();
        testNewArrivals();
        testOvertaking();
        testStrongholds();
        testThunder();
        testTalentsAndKeep();
        testCamp();
        testTransactions();
        testOrders();
        testSignalPreview();
        testSpirits();
        testCommanders();
        testBossesAndGate();
        testPriorities();
        testSiteEffects();
        testFocus();
        testFormationsAndGuards();
        testFrameRates();
        testCheckpoint();
        for (int i = 0; i < Battle.STAGES.length; i++) {
            testMap(Battle.STAGES[i]);
            testMap(Battle.PASSES[i]);
            testMap(Battle.PINCERS[i]);
            testMap(Battle.RINGS[i]);
            testMap(Battle.CARAVANS[i]);
            testMap(Battle.WATCHES[i]);
            testTwoRoads(i);
            check(Battle.PASSES[i].pathLength!=Battle.STAGES[i].pathLength,"different fort approaches");
            testGateThreat(i);
            testLastBendOrders(i);
            for (int commander = 0; commander < Battle.HERO_NAMES.length; commander++) {
                for(Battle.Mode mode:Battle.Mode.values()) {
                    testCampaign(i,commander,true,mode);
                    testCampaign(i,commander,false,mode);
                }
            }
        }
        System.out.println("BattleTest passed (" + checks + " checks including frame watchdogs)");
    }
}
