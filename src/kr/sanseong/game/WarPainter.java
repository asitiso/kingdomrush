package kr.sanseong.game;

import android.content.Context;
import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PathMeasure;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;

import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Random;

/** Draws the 960 × 480 battlefield. Game coordinates and touch coordinates share the same ground plane. */
public final class WarPainter {
    private static final int W = 960, H = 480;
    private static final float GATE_CENTER_LIMIT=Battle.GATE_CENTER_LIMIT;
    private static final RectF PAINTED_WORLD=new RectF(FieldCamera.LEFT,FieldCamera.TOP,FieldCamera.RIGHT,FieldCamera.BOTTOM);
    private static final String[] PIECES = {"watchtower", "stone_thrower", "winch", "commander",
            "infantry", "cavalry", "armored", "boss", "gate", "bow_hero", "shield_chief", "horse_chief", "drum_chief",
            "pavilion", "pine_crag", "watch_wall", "thatched_homes", "supply_camp", "willow_bank", "beacon", "pine_cliff", "grain_cart",
            "loam_site", "stone_site", "timber_site", "watchtower_2", "stone_thrower_2", "winch_2",
            "watchtower_3", "stone_thrower_3", "winch_3", "guard_stand", "guard_thrust", "guard_walk", "guard_brace",
            "silla_infantry", "silla_cavalry", "silla_armored", "sui_infantry", "sui_cavalry", "sui_armored",
            "tang_infantry", "tang_cavalry", "tang_armored", "sword_move", "sword_strike",
            "bow_ride", "bow_shoot", "camp1", "camp2", "camp3", "gate0", "gate1", "gate2",
            "drummer0","drummer1","drummer2","frost0","frost1","frost2",
            "stance0","stance1","stance2","stance3","site_badge",
            "thunder1","thunder2","thunder3","thunder4","citadel0","citadel1","citadel2",
            "promotion","shortage","focus",
            "ember1","ember2","ember3","ember4","breeze1","breeze2","breeze3","breeze4",
            "lunar1","lunar2","lunar3","lunar4","briar1","briar2","briar3","briar4",
            "resonance1","resonance2","resonance3","resonance4"};
    private static final int SCENERY=13, SITE=22, TOWER_RANK_2=25;
    static final int GUARD=31;
    static final int CAMP=48;
    static final int KEEP=51;
    private static final int DRUM=54,ICE=57;
    private static final int STANCE=60, SITE_BADGE=64, THUNDER=65, CITADEL=69;
    private static final int PROMOTION=72, SHORTAGE=73, FOCUS=74;
    private static final int RITUAL=75;
    static int heroPiece(int hero) {
        return hero==Battle.DRUMMER?DRUM:hero==Battle.FROST?ICE:hero==1?9:3;
    }
    static int towerPiece(int type,int level) {
        if(type>=Battle.EMBER)return RITUAL+4*(type-Battle.EMBER)+level-1;
        if(type==Battle.CAMP)return CAMP+level-1;
        if(type==Battle.THUNDER)return THUNDER+level-1;
        return level==1?type:TOWER_RANK_2+(level-2)*3+type;
    }
    static int alternatePiece(int type) {
        return type>=Battle.THUNDER ? towerPiece(type,4) : STANCE+type;
    }
    // Local landmarks: prop, world x, foot y, width and height. Leave each road bend and building site legible.
    private static final int[][][] LANDMARKS={
            {{0,210,137,90,62},{8,85,229,48,37},{3,107,389,90,58},{4,232,417,64,43},
             {1,633,397,91,59},{6,864,309,44,46}},
            {{0,280,124,87,63},{2,370,108,78,50},{6,919,135,44,45},{4,91,238,58,39},
             {8,541,287,50,39},{3,773,329,89,57}},
            {{8,89,224,49,39},{2,409,90,80,53},{5,571,164,85,56},{6,904,122,47,49},
             {4,370,351,62,43},{3,807,354,90,57}},
            {{2,238,87,83,55},{6,557,144,50,52},{0,882,184,83,57},
             {4,72,321,61,40},{3,168,360,92,61},{7,309,399,77,57}}
    };
    // Each chapter has a ground, foothill, trail and grass colour.
    private static final int[][] INKS = {
            {0xffa5aa79, 0xff637d67, 0xffe5c293, 0xff7d8859},
            {0xffa2af91, 0xff526f72, 0xffdac3a0, 0xff748970},
            {0xffb7b48b, 0xff486d67, 0xffe7c58f, 0xff78876d},
            {0xffab9275, 0xff676b70, 0xffdcb48b, 0xff8c7c60},
            {0xffb99957, 0xffab6243, 0xffeab683, 0xffa7794b},
            {0xff9fbb67, 0xff4a7e70, 0xffebc38f, 0xff6f9548},
            {0xff96b171, 0xff4a7370, 0xffdbba92, 0xff819050},
            {0xffafbeee, 0xff4a66a5, 0xff93a6d2, 0xffe1ecfa},
            {0xffb5c96b, 0xff507751, 0xffecb676, 0xff87a34c},
            {0xff95ba77, 0xff264f43, 0xffe5caaa, 0xff8a9c4e},
            {0xffcc894e, 0xff993f37, 0xffffda96, 0xff94773f},
            {0xff726b9c, 0xff343772, 0xffd3c9e6, 0xff50325c},
            {0xff94bf71, 0xff45744e, 0xfff0bf88, 0xff74a754},
            {0xffcf9649, 0xff994226, 0xfff9d5a4, 0xffbe6536},
            {0xffe4bb65, 0xff407578, 0xffefbb8e, 0xff8d8844},
            {0xffaac9e0, 0xff40518c, 0xffafc5eb, 0xffdfebfe},
            {0xffb6bf71, 0xff667528, 0xfff1c783, 0xffbdaa40},
            {0xff549c7f, 0xff527d62, 0xffe9cc9f, 0xff95b95a},
            {0xffdbbe87, 0xff936d42, 0xffc99863, 0xffceaf7d},
            {0xffca8f68, 0xff753d2c, 0xfff2c77d, 0xffb26d37},
            {0xff216452, 0xff214450, 0xff91a999, 0xff4c7778},
            {0xff584987, 0xff1e2342, 0xffb0aed0, 0xff444085},
            {0xff244153, 0xff1b2332, 0xff84959e, 0xff38416e},
            {0xff4b4573, 0xff14253d, 0xffa397bd, 0xff51479a}
    };
    private static final int INK = 0xff263534, JADE = 0xff70efcc, GOLD = 0xfff4ca76;
    private static final int[] CHAPTER_WASH = {0x08d6ad5e, 0x09287469, 0x0b22798a, 0x0a8e544b,
            0x0bc24616,0x075b7752,0x05346272,0x05243656,
            0x056dad70,0x0b183e46,0x0cac3316,0x0d1d1c54,
            0x05e69a89,0x05cb5535,0x05e0bf64,0x0b164a7f,
            0x05cb5b17,0x06217561,0x075b97bf,0x09b2420e,
            0x080e3d4b,0x080d1064,0x09133944,0x073a193d};
    private static final float[][] RIVER = {{500,-25}, {533,85}, {538,160}, {553,243},
            {604,350}, {625,415}, {654,505}};
    private static final float[][] ISLAND_WEST={{349,-45},{372,127},{359,265},{371,521}};
    private static final float[][] ISLAND_EAST={{705,-45},{658,156},{657,336},{682,521}};

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final android.graphics.DashPathEffect nextRangeDash=new android.graphics.DashPathEffect(new float[]{6,5},0);
    private final Paint imagePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    // Adjacent scenery tiles share an edge. Antialiasing each rectangle leaves seams.
    private final Paint sceneryPaint = new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private final android.graphics.LightingColorFilter impactInk=new android.graphics.LightingColorFilter(0xfffbecdb,0x00826431);
    private Sheet fx,roadside,talents,trailEdges,localAid,walls,paving,plinths,standards,volleys;
    // Row in the landmark sheet, centre x, foot y, width. Keep both approaches and the eight sites clear.
    private static final int[][][] SCENES={
            {{1,59,260,64},{2,342,154,28},{0,253,402,105},{2,452,284,47},{1,627,399,72},{2,878,378,43}},
            {{1,215,286,57},{2,63,372,43},{0,413,404,87},{0,608,227,87},{2,720,380,48},{1,855,150,50}},
            {{1,64,235,66},{2,251,391,78},{0,447,306,50},{2,586,120,51},{0,700,396,82},{1,878,386,58}},
            {{1,58,286,51},{0,246,361,90},{2,449,282,35},{1,619,171,36},{2,563,388,55},{1,877,374,51}}
    };
    private Sheet landmarkArt;
    // Atlas cell, centre x, ground contact y and width. Locations are surveyed against
    // both roads, the tallest possible towers, gate and command bar before placement.
    private static final String[] VERGE_ART={"hillsides","moonbanks","waysides"};
    private static final int[][][] VERGES={
            {{0,332,169,81},{3,842,406,81},{26,530,229,48},{30,482,377,58}},
            {{20,158,409,81},{0,560,451,81},{24,174,293,56},{25,490,345,54}},
            {{21,314,299,81},{23,896,323,81},{6,428,408,68},{29,678,201,46},{30,242,357,54}},
            {{5,788,186,80},{4,704,385,81},{31,458,181,57},{28,186,281,52}},
            {{7,488,282,81},{4,716,307,68},{5,230,313,81},{29,62,261,54},{28,822,365,58},{30,318,377,52}},
            {{0,776,343,68},{20,422,355,81},{3,242,358,81},{26,442,285,57},{24,910,257,50},{27,230,165,45}},
            {{23,260,299,81},{20,926,307,68},{21,122,388,80},{25,154,293,50},{30,457,385,60},{27,814,177,47}},
            {{9,944,158,68},{11,548,211,43},{8,650,310,60},{10,806,350,75},{35,218,273,52},{34,550,165,54},{35,78,333,41}},
            {{23,938,347,81},{20,548,415,80},{27,538,201,38},{24,130,277,41}},
            {{20,902,352,75},{0,128,418,75},{25,322,402,59},{26,538,286,39},{24,678,205,36}},
            {{5,932,133,81},{7,614,414,81},{29,539,403,49},{31,394,265,37},{28,174,398,38}},
            {{13,944,335,64},{12,374,438,81},{32,646,373,56},{33,487,403,49}},
            {{0,128,140,58},{3,470,150,68},{3,98,362,58},{3,752,412,81},{1,554,422,68},{0,368,427,81},{26,478,381,56},{27,834,401,50}},
            {{4,494,138,66},{2,614,233,43},{7,296,309,43},{5,926,331,68},{7,98,354,81},{5,464,379,81},{28,566,373,56},{29,870,393,57}},
            {{2,482,138,58},{6,920,378,68},{21,176,395,81},{23,464,419,81},{20,626,421,68},{30,906,261,55},{27,94,385,57},{29,546,393,56}},
            {{10,482,149,68},{11,692,170,34},{9,320,259,36},{11,26,349,81},{8,746,398,68},{8,476,422,81},{34,402,381,46},{35,854,393,53}},
            {{3,386,118,47},{3,938,140,58},{0,704,209,40},{7,236,261,44},{0,788,355,68},{3,116,370,81},{1,626,379,81},{3,278,408,68},{24,606,293,52},{26,86,297,49},{27,862,353,51}},
            {{21,632,132,58},{20,212,188,58},{20,452,207,47},{1,920,332,68},{20,104,379,68},{0,722,403,81},{20,404,409,81},{25,738,258,46},{24,586,297,43},{25,46,193,53}},
            {{22,728,243,58},{7,260,251,47},{22,134,343,68},{22,530,396,81},{23,854,401,81},{23,698,408,58},{6,362,414,68},{29,90,269,50},{27,434,393,50}},
            {{5,440,134,58},{6,86,164,58},{7,290,239,47},{7,902,372,81},{4,98,385,68},{4,278,409,81},{5,644,409,68},{31,138,325,60},{29,910,301,54},{30,570,385,58}},
            {{18,776,122,47},{16,914,144,58},{12,404,297,48},{13,98,403,68},{18,266,410,81},{18,620,411,68},{19,896,412,80},{33,550,225,39},{32,170,385,46}},
            {{15,338,129,58},{13,38,278,58},{19,494,289,47},{14,944,365,81},{16,584,413,68},{12,740,420,68},{13,254,421,81},{32,758,258,47},{33,346,279,39}},
            {{15,788,133,68},{14,74,133,58},{12,494,138,68},{16,932,157,47},{15,944,405,58},{16,230,418,80},{15,626,420,81},{32,330,397,53},{33,458,189,44}},
            {{12,848,137,67},{13,500,288,55},{13,926,385,81},{16,80,402,57},{17,236,404,81},{17,716,414,47},{14,572,425,68},{33,150,381,59},{32,318,397,48}}
    };
    private Motion march, captains, run, action, escort, vanguard, reinforcements,wardens,lords,adepts,beasts;
    private boolean innerKeep;
    private Motion lords() {
        if(lords==null)lords=new Motion(assets,"siege_lords",new int[]{66,62,66,66},new int[]{69,74,66,72});
        return lords;
    }
    private Sheet hawk,journey,summons,muster,ritual,petals;
    private final Paint pool=new Paint(Paint.ANTI_ALIAS_FLAG),glow=new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final float LIGHT=Battle.LAMP_RADIUS;
    private int marchingArmy=-1;
    private static final int GLINT=0,ROCKS=1,CUT=2,FIRE=3,PUFF=4,RALLY=5;
    private static final class Sheet {
        final Bitmap image;
        final Rect[] frames;
        private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
        private final RectF box=new RectF();
        Sheet(AssetManager assets,String name,int rows,int cols) {
            image=load(assets,"pieces/"+name+".png");
            if(image==null) throw new IllegalStateException("Missing atlas "+name);
            frames=new Rect[rows*cols];
            int w=image.getWidth()/cols,h=image.getHeight()/rows;
            int[] pixels=new int[w*h];
            for(int i=0;i<frames.length;i++) {
                int x=(i%cols)*w,y=(i/cols)*h;
                frames[i]=tightAlphaBounds(image,x,y,x+w,y+h,pixels);
            }
        }
        void stamp(Canvas c,int id,float x,float foot,float width,float alpha) {
            if(alpha<=0 || width<1) return;
            Rect frame=frames[id];
            float h=width*frame.height()/frame.width();
            ink.setAlpha(Math.min(255,(int)(alpha*255)));
            box.set(x-width*.5f,foot-h,x+width*.5f,foot);
            c.drawBitmap(image,frame,box,ink);
        }
    }
    private final Path brush = new Path();
    /** Four authored contacts per gait. Use a constant scale within each row, even in flight. */
    private static final class Motion {
        final Sheet poses;
        final Bitmap[] levels=new Bitmap[2];
        final Rect[][] sources;
        final float[] scales;
        final int[] heights;
        final RectF feet=new RectF();
        Motion(AssetManager assets,String file,int[] heights,int[] widths) {
            this.heights=heights;
            poses=new Sheet(assets,file,heights.length,4);
            sources=new Rect[2][poses.frames.length];
            scales=new float[heights.length];
            // Sample the transparent gutters along with the edges before the much smaller
            // overview render. Direct sampling of the source leaves broken black contours.
            Bitmap last=poses.image;
            for(int i=0;i<levels.length;i++) {
                levels[i]=Bitmap.createScaledBitmap(last,last.getWidth()/2,last.getHeight()/2,true);
                last=levels[i];
                int ratio=2<<i;
                for(int f=0;f<poses.frames.length;f++) {
                    Rect a=poses.frames[f];
                    sources[i][f]=new Rect(a.left/ratio,a.top/ratio,(a.right+ratio-1)/ratio,(a.bottom+ratio-1)/ratio);
                }
            }
            for(int kind=0;kind<heights.length;kind++) {
                float tallest=0, widest=0;
                for(int i=0;i<4;i++) {
                    Rect r=poses.frames[4*kind+i];
                    tallest=Math.max(tallest,r.height());
                    widest=Math.max(widest,r.width());
                }
                scales[kind]=Math.min(heights[kind]/tallest,widths[kind]/widest);
            }
        }
        void draw(Canvas c,int kind,int pose,Paint ink,float screenScale,boolean traveling) {
            int frame=4*kind+pose;
            float scale=scales[kind]*screenScale;
            int lod=scale<=.27f?1:scale<=.55f?0:-1,ratio=lod<0?1:2<<lod;
            Rect part=lod<0?poses.frames[frame]:sources[lod][frame];
            float w=part.width()*ratio*scales[kind], h=part.height()*ratio*scales[kind];
            // The tucked legs of a galloping horse do not touch the road.
            float ankle=traveling && kind==1 && (pose&1)==0?1-Math.min(5,Math.max(0,heights[kind]-h)*.72f):1;
            float anchor=.5f;
            if(!traveling) {
                // Anchor the torso, not the extended arm or fan.
                if(kind==0 && pose==1)anchor=.40f;
                if(kind==3 && (pose==1 || pose==2))anchor=.42f;
            }
            feet.set(-w*anchor,ankle-h,w*(1-anchor),ankle);
            c.drawBitmap(lod<0?poses.image:levels[lod],part,feet,ink);
        }
    }
    private final RectF dst = new RectF();
    private final RectF iconBox = new RectF();
    private final Bitmap[] pieces = new Bitmap[PIECES.length];
    private final Rect[] crops = new Rect[PIECES.length];
    private final Bitmap[][] smallerPieces = new Bitmap[PIECES.length][3];
    private float fieldPixelScale=1;
    private final AssetManager assets;
    private int activeChapter = -1;
    private final Rect borderSource=new Rect();
    private final RectF summonBounds=new RectF();
    private final float[] borderX=new float[4], borderY=new float[4];
    private final int[] texX=new int[4],texY=new int[4];
    private final Paint edgeShade = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Bitmap chapterGround;
    // Horizontal bands by field, not faction. A night watch and the daytime pass have
    // the same defenders but very different palettes. Load only the pair in view.
    private static final int[] MOUNTAINS={0,2,0,1, 1,0,2,3, 0,2,1,4, 0,1,0,3, 0,2,0,1, 4,5,4,5};
    private static final int[] TREES={0,0,0,1, 1,0,0,2, 0,0,1,3, 0,1,0,2, 0,0,0,1, 3,3,3,3};
    private final Paint landscapePaint=new Paint(Paint.FILTER_BITMAP_FLAG | Paint.DITHER_FLAG);
    private int highland=-1,wood=-1;
    private Bitmap distant,near;
    private int[] entityKind = new int[64], entityIndex = new int[64];
    private float[] entityY = new float[64];
    private final float[] barX=new float[88],barY=new float[88],barRadius=new float[88];
    private int bars;
    private int entityCount;

    public WarPainter(Context context) {
        assets = context.getAssets();
        edgeShade.setShader(new RadialGradient(W*.5f, H*.5f, W*.61f,
                new int[]{0x00242e35,0x00242e35,0x45223138}, new float[]{0,.66f,1}, Shader.TileMode.CLAMP));
    }

    private void prepareImpacts() {
        fx=new Sheet(assets,"effects",2,3);
        muster=new Sheet(assets,"muster",2,2);
        talents=new Sheet(assets,"talents",2,3);
        // This arc reaches 9 pixels into the nominal gutter in the source illustration.
        talents.frames[0].set(tightAlphaBounds(talents.image,0,0,265,256));
        talents.frames[1].set(tightAlphaBounds(talents.image,265,0,505,256));
        talents.frames[2].set(tightAlphaBounds(talents.image,505,0,768,256));
    }
    private void prepareOfficers() {
        if(run==null) {
            run=new Motion(assets,"heroes_run",new int[]{48,52,48,48},new int[]{54,60,54,54});
            action=new Motion(assets,"heroes_cast",new int[]{48,52,48,48},new int[]{60,60,55,57});
            captains=new Motion(assets,"captains",new int[]{55,55,55},new int[]{62,66,61});
            escort=new Motion(assets,"escort",new int[]{55,34,34},new int[]{64,33,43});
            vanguard=new Motion(assets,"vanguard",new int[]{46,36,42,43},new int[]{49,46,43,49});
        }
    }
    private void prepareVeterans(Battle b) {
        int first=b.heroType/2,second=b.ally==null?-1:b.ally.type/2;
        if(reinforcements==null && (first==Battle.FALCON/2 || second==Battle.FALCON/2)) {
            reinforcements=new Motion(assets,"reinforcements",new int[]{48,50,48,50},new int[]{55,56,56,57});
            hawk=new Sheet(assets,"hawk_fx",2,3);
        }
        if(wardens==null && (first==Battle.LOTUS/2 || second==Battle.LOTUS/2)) {
            wardens=new Motion(assets,"dawnrun",new int[]{49,52,49,52},new int[]{56,59,55,59});
            petals=new Sheet(assets,"petal_fx",2,4);
        }
    }
    private void prepareVisitors(boolean includeBeasts) {
        if(adepts==null)adepts=new Motion(assets,"ritualmen",new int[]{39,39,41,41},new int[]{45,44,45,43});
        if(beasts==null && includeBeasts)beasts=new Motion(assets,"forestfolk",new int[]{34,32,35,37},new int[]{44,41,45,46});
    }
    // The book owns a brush set, leaving the active field's marching army untouched.
    void prepareEntry(int front,int kind,boolean inner) {
        if(kind<=2 && marchingArmy!=front) {
            march=new Motion(assets,"stride"+front,new int[]{34,38,40},new int[]{41,48,41});
            marchingArmy=front;
        }
        if(kind==Battle.VANGUARD || kind==3 && !inner)prepareOfficers();
        if(kind>=Battle.ADEPT)prepareVisitors(kind==Battle.BEAST);
        if(inner)lords();
    }
    void drawEntry(Canvas c,int front,int kind,boolean inner,float scale,float seconds) {
        innerKeep=inner;fieldPixelScale=scale;
        int frame=((int)(seconds*(kind==1 || kind==Battle.BEAST && front==1?10:7)))&3;
        float arc=(float)Math.sin(seconds*9);
        c.drawOval(-19,-2,19,3,fill(0x76312416));
        c.save();
        c.translate(0,kind==Battle.BEAST && front==1?-10+arc*2:-Math.abs(arc));
        enemyPose(c,kind,front,frame);
        c.restore();
    }
    // The training view uses the same animation sheets without switching the live battlefield.
    void prepareDrill(Battle b) {
        if(fx==null)prepareImpacts();
        if(march==null) {
            march=new Motion(assets,"stride0",new int[]{34,38,40},new int[]{41,48,41});
            marchingArmy=0;
        }
        prepareOfficers();
        prepareVeterans(b);
        if(volleys==null && b.heroType==Battle.DRUMMER)volleys=new Sheet(assets,"volleys",3,4);
    }
    void drawDrill(Canvas c,Battle b,float scale) {
        fieldPixelScale=scale;
        innerKeep=false;
        bars=0;
        if(b.towers[0]!=null) {
            tower(c,b.towers[0],false);
            if(b.drumTime>0)talents.stamp(c,5,69,49-(2-b.drumTime)*11%9,20,.96f);
        }
        for(Battle.Effect fx:b.effects)if(fx.ground())effect(c,fx);
        enemy(c,b.enemies.get(1),b);
        hero(c,b,b.hero);
        for(Battle.Guard g:b.guards)guard(c,g);
        enemy(c,b.enemies.get(0),b);
        enemy(c,b.enemies.get(2),b);
        for(Battle.Effect fx:b.effects)if(!fx.ground())effect(c,fx);
        for(Battle.Enemy e:b.enemies)enemyStatus(c,e,b.stageIndex);
        crown(c,b.hero,JADE);
    }

    void preparePractice(Battle b) {
        prepareDrill(b);
        if(volleys==null)volleys=new Sheet(assets,"volleys",3,4);
        if(b.towers[0].type>=Battle.EMBER)signs();
    }
    void drawPractice(Canvas c,Battle b,float scale) {
        fieldPixelScale=scale; innerKeep=false; bars=0;
        briarPatches(c,b);
        for(Battle.Tower t:b.towers)if(t!=null) {
            tower(c,t,false);
            if(b.rhythm(t.x,t.y,t)>0)signs().stamp(c,14,t.x+22,t.y-29-b.time*8%6,19,1);
        }
        for(Battle.Enemy e:b.enemies)enemy(c,e,b);
        for(Battle.Guard g:b.guards)guard(c,g);
        for(Battle.Effect e:b.effects)effect(c,e);
        for(Battle.Enemy e:b.enemies)enemyStatus(c,e,0);
    }
    private void prepareFieldArt() {
        if(fx==null)prepareImpacts();
        roadside=new Sheet(assets,"roadside",2,2);
        trailEdges=new Sheet(assets,"trail_edges",3,4);
        paving=new Sheet(assets,"paving",3,4);
        plinths=new Sheet(assets,"plinths",2,2);
        localAid=new Sheet(assets,"regional_fx",2,2);
        standards=new Sheet(assets,"windcolors",4,4);
        if(volleys==null)volleys=new Sheet(assets,"volleys",3,4);
        walls=new Sheet(assets,"walls",2,2);
    }
    private Sheet signs() {
        if(ritual==null)ritual=new Sheet(assets,"invocations",3,5);
        return ritual;
    }

    // Most pieces are never used on a given front. A menu preview and its field sprite share one decode.
    private boolean ready(int i) {
        if(crops[i]==null) {
            Bitmap piece=load(assets,"pieces/"+PIECES[i]+".png");
            pieces[i]=piece;
            crops[i]=piece==null?new Rect():tightAlphaBounds(piece,0,0,piece.getWidth(),piece.getHeight());
        }
        return pieces[i]!=null;
    }

    private static Bitmap load(AssetManager assets, String name) {
        try (InputStream file = assets.open(name)) {
            BitmapFactory.Options options = new BitmapFactory.Options();
            options.inScaled = false;
            return BitmapFactory.decodeStream(file, null, options);
        } catch (IOException ignored) {
            return null;
        }
    }

    boolean prepared(int stage) { return stage==activeChapter && chapterGround!=null; }
    void prepareChapter(int stage) {
        if (stage != activeChapter) {
            if(roadside==null)prepareFieldArt();
            activeChapter = stage;
            int faction=stage%Battle.STAGES.length;
            if(marchingArmy!=faction) {
                march=new Motion(assets,"stride"+faction,new int[]{34,38,40},new int[]{41,48,41});
                marchingArmy=faction;
            }
            prepareOfficers();
            prepareVisitors(stage>=8);
            chapterGround=null;
            Bitmap painting=load(assets,stage==0?"terrain.jpg":"terrain"+stage+".jpg");
            if(painting==null && stage!=0) painting=load(assets,"terrain.jpg");
            fieldPixelScale=1.5f;
            chapterGround=landscape(Battle.map(stage),stage,painting);
            for(int i=0;i<3;i++)ready(SITE+i);
            ready(SITE_BADGE);ready(SHORTAGE);
            ready(stage/Battle.STAGES.length==Battle.Mode.SIEGE.ordinal()?CITADEL:KEEP);
            chapterGround.prepareToDraw();
        }
    }

    private static Rect tightAlphaBounds(Bitmap image, int left, int top, int right, int bottom) {
        if(!image.hasAlpha())return new Rect(left,top,right,bottom);
        return tightAlphaBounds(image,left,top,right,bottom,new int[(right-left)*(bottom-top)]);
    }

    private static Rect tightAlphaBounds(Bitmap image,int left,int top,int right,int bottom,int[] pixels) {
        Rect original = new Rect(left, top, right, bottom);
        if (!image.hasAlpha()) return original;
        // Reuse a cell buffer across the sheet. Only the outermost pixels on a row
        // can expand its bounds, so avoid walking the opaque center of each sprite.
        int width=right-left;
        image.getPixels(pixels,0,width,left,top,width,bottom-top);
        int minX = right, maxX = left-1, minY = bottom, maxY = top-1;
        for (int y = top; y < bottom; y++) {
            int offset=(y-top)*width,first=0,last=width-1;
            while(first<width && (pixels[offset+first]>>>24)<50)first++;
            if(first==width)continue;
            while(last>first && (pixels[offset+last]>>>24)<50)last--;
            minX=Math.min(minX,left+first); maxX=Math.max(maxX,left+last);
            minY=Math.min(minY,y); maxY=y;
        }
        if (maxY < minY) return original;
        return new Rect(Math.max(left, minX-2), Math.max(top, minY-2),
                Math.min(right, maxX+3), Math.min(bottom, maxY+3));
    }

    /** Contain an illustrated piece in the supplied UI icon slot, keeping its alpha and proportions. */
    public void drawPiece(Canvas c, int index, RectF bounds) {
        drawPiece(c,index,bounds,1);
    }

    private void drawPiece(Canvas c, int index, RectF bounds, float pixelScale) {
        if (index < 0 || index >= PIECES.length || bounds.isEmpty()) return;
        float x = bounds.centerX(), y = bounds.centerY();
        if (!ready(index)) {
            c.save(); c.translate(x, y);
            float scale = Math.min(bounds.width(), bounds.height()) / 44f;
            c.scale(scale, scale); silhouette(c, index); c.restore();
            return;
        }
        Rect src = crops[index];
        float scale = Math.min(bounds.width()/src.width(), bounds.height()/src.height());
        float halfW = src.width()*scale/2, halfH = src.height()*scale/2;
        dst.set(x-halfW, y-halfH, x+halfW, y+halfH);
        paintPiece(c,index,dst,pixelScale);
    }

    // Average four source pixels per step so thin ink strokes survive both the overview and pinch zoom.
    private void paintPiece(Canvas canvas,int index,RectF target,float pixelScale) {
        Bitmap bitmap=pieces[index];
        Rect source=crops[index];
        int w=source.width(),h=source.height();
        float pixelsWide=target.width()*pixelScale,pixelsHigh=target.height()*pixelScale;
        Bitmap[] levels=smallerPieces[index];
        for(int i=0;i<levels.length && w/2>=pixelsWide && h/2>=pixelsHigh;i++) {
            w/=2; h/=2;
            if(levels[i]==null) {
                levels[i]=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
                Canvas reduced=new Canvas(levels[i]);
                // Cached levels must not inherit the placement preview's translucent alpha.
                reduced.drawBitmap(bitmap,source,new Rect(0,0,w,h),sceneryPaint);
            }
            bitmap=levels[i]; source=null;
        }
        canvas.drawBitmap(bitmap,source,target,imagePaint);
    }

    private void groundedPiece(Canvas c, int index, float x, float foot, float width, float height) {
        float drawH = height;
        if (ready(index)) {
            Rect src = crops[index];
            drawH = Math.min(height, width * src.height() / src.width());
        }
        iconBox.set(x-width/2, foot-drawH, x+width/2, foot);
        drawPiece(c, index, iconBox,fieldPixelScale);
    }

    private void horizons(int stage) {
        if(highland!=MOUNTAINS[stage]) {
            highland=MOUNTAINS[stage];
            Bitmap raw=load(assets,"pieces/ridge"+highland+".jpg");
            if(raw!=null) {
                distant=Bitmap.createBitmap(raw.getWidth(),raw.getHeight(),Bitmap.Config.ARGB_8888);
                Canvas art=new Canvas(distant);
                art.drawBitmap(raw,0,0,null);
                Paint haze=new Paint();
                haze.setShader(new LinearGradient(0,0,0,raw.getHeight(),
                        new int[]{0xff000000,0xff000000,0xc6000000,0x00000000},
                        new float[]{0,.61f,.78f,1},Shader.TileMode.CLAMP));
                haze.setXfermode(new android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.DST_IN));
                art.drawRect(0,0,raw.getWidth(),raw.getHeight(),haze);
            } else distant=null;
        }
        if(wood!=TREES[stage]) {
            wood=TREES[stage];
            near=load(assets,"pieces/grove"+wood+".png");
        }
    }
    /** On tall or very wide screens extend only scenery outside the playable roads.
     * A reflected border would duplicate buildings. Preserve the centre pixel for pixel. */
    public void drawBackdrop(Canvas c, int stage, float left, float top, float right, float bottom) {
        if(!prepared(stage))throw new IllegalStateException("Field artwork has not been prepared");
        summonBounds.set(left+3,top+(bottom-top)*.16f,right-3,bottom-(bottom-top)*.21f);
        if(PAINTED_WORLD.contains(left,top,right,bottom)) {
            c.drawBitmap(chapterGround,null,PAINTED_WORLD,imagePaint); return;
        }
        // Excess height reveals distant peaks and tree crowns. A narrow overlap keeps
        // the terrain continuous while zooming past the original art's boundary.
        boolean peaks=top<FieldCamera.TOP-5, trees=bottom>FieldCamera.BOTTOM+5;
        if(peaks || trees)horizons(stage);
        float mountain=peaks && distant!=null?Math.min(1,(FieldCamera.TOP-5-top)/38):0;
        float grove=trees && near!=null?Math.min(1,(bottom-FieldCamera.BOTTOM-5)/36):0;
        // Keep continuous coverage even on a nearly square window and during a drag.
        float sky=Math.min(-202,top);
        float surfaceTop=mountain>=1?Math.max(sky*.44f-5,top):top;
        float surfaceBottom=grove>=1?Math.min(bottom,Math.max(600,446+(bottom-446)*.83f)):bottom;
        int cols=drawAxis(borderX,texX,chapterGround.getWidth(),PAINTED_WORLD.left,PAINTED_WORLD.right,
                -12,984,left,right);
        int rows=drawAxis(borderY,texY,chapterGround.getHeight(),PAINTED_WORLD.top,PAINTED_WORLD.bottom,
                16,428,surfaceTop,surfaceBottom);
        for(int row=0;row<rows;row++)for(int col=0;col<cols;col++) {
            borderSource.set(texX[col],texY[row],texX[col+1],texY[row+1]);
            dst.set(borderX[col],borderY[row],borderX[col+1],borderY[row+1]);
            c.drawBitmap(chapterGround,borderSource,dst,sceneryPaint);
        }
        float l=Math.min(left,FieldCamera.LEFT),r=Math.max(right,FieldCamera.RIGHT);
        if(mountain>0) {
            dst.set(l,sky,r,-5);
            landscapePaint.setAlpha(Math.round(255*mountain));
            c.drawBitmap(distant,null,dst,landscapePaint);
        }
        if(grove>0) {
            float end=Math.max(614,bottom);
            if(surfaceBottom<bottom)c.drawRect(l,surfaceBottom-1,r,bottom,fill(0xff142728));
            dst.set(l,446,r,end);
            landscapePaint.setAlpha(Math.round(255*grove));
            c.drawBitmap(near,null,dst,landscapePaint);
        }
    }
    private static int drawAxis(float[] dest,int[] tex,int pixels,float min,float max,
                                float innerStart,float innerEnd,float start,float end) {
        float unit=pixels/(max-min);
        int n=0;
        dest[0]=Math.min(start,min); tex[0]=0;
        if(start<min) {dest[++n]=innerStart; tex[n]=Math.round((innerStart-min)*unit);}
        if(end>max) {dest[++n]=innerEnd; tex[n]=Math.round((innerEnd-min)*unit);}
        dest[++n]=Math.max(end,max); tex[n]=pixels;
        return n;
    }

    private static int trailColour(int chapter) {
        return (INKS[chapter][2]&0xffffff)|(vergeSeason(chapter)==3?0xd7000000:0xbe000000);
    }

    public void draw(Canvas c, Battle b, int selectedPad,int previewType, Battle.Hero previewingHero, int scoutRoutes,float pixelsPerWorldUnit) {
        int stage = b.mapIndex();
        innerKeep=b.lord!=null;
        fieldPixelScale=pixelsPerWorldUnit;
        prepareVeterans(b);
        if(b.mode.sideStory() && journey==null) {
            journey=new Sheet(assets,"grainpath",3,4);
            pool.setShader(new RadialGradient(0,0,LIGHT,new int[]{0x99ffe896,0x65ffbd51,0x30ffad44,0x00ffac41},
                    new float[]{0,.36f,.81f,1},Shader.TileMode.CLAMP));
            glow.setShader(new RadialGradient(0,0,18,0xd7fff58a,0x00ffac24,Shader.TileMode.CLAMP));
        }
        if(summons==null && b.signal()!=Battle.Signal.BEACON)
            summons=new Sheet(assets,"guardian_summons",2,2);
        atmosphere(c,b);
        if(b.mode==Battle.Mode.NIGHT) {
            boolean showRange=b.phase==Battle.Phase.PREP || previewingHero!=null || selectedPad>=0;
            lightPool(c,b.hero,false,showRange);
            lightPool(c,b.ally,true,showRange);
        }
        if(b.wagon!=null && !b.wagon.arrived) {
            Battle.Wagon w=b.wagon;
            boolean escort=w.covered(b);
            float r=Battle.ESCORT_RADIUS;
            if(b.phase==Battle.Phase.PREP || w.threatened || previewingHero!=null) {
                c.drawCircle(w.x,w.y,r,fill(w.threatened?0x28ff472f:0x171a817c));
                c.drawCircle(w.x,w.y,r,stroke(w.threatened?0xcbac321b:0x993a5544,2.8f));
                c.drawCircle(w.x,w.y,r-1,stroke(w.threatened?0xffff9c53:escort?0xff88fff9:0xeefff0a1,1.4f));
            }
        }
        Battle.Enemy marked=null;
        briarPatches(c,b);
        if(b.stageIndex==3)for(int i=0;i<b.enemies.size();i++) {
            Battle.Enemy e=b.enemies.get(i);
            if(!b.darkens(e))continue;
            c.drawCircle(e.x,e.y,Battle.DUSK_RANGE,fill(0x273a123b));
            c.drawCircle(e.x,e.y,Battle.DUSK_RANGE,stroke(0x8fd5314b,1.45f));
        }
        boolean proposal=selectedPad>=0 && previewType>=0 && b.towers[selectedPad]==null;
        if(proposal) {
            float[] plot=b.stage.pads[selectedPad];
            float radius=Battle.range(previewType,1);
            c.drawCircle(plot[0],plot[1],radius,fill(0x216ad7be));
            roadReach(c,b.stage,plot[0],plot[1],radius,false);
            c.drawCircle(plot[0],plot[1],radius,stroke(0xdb234137,3.5f));
            c.drawCircle(plot[0],plot[1],radius,stroke(0xffc8fadb,1.6f));
            if(previewType==Battle.CAMP) {
                b.stage.nearestRoad(plot[0],plot[1],rallyPreview);
                campFlag(c,rallyPreview[0],rallyPreview[1],true);
            }
        }
        if (selectedPad >= 0 && selectedPad < b.towers.length && b.towers[selectedPad] != null) {
            Battle.Tower tower = b.towers[selectedPad];
            marked=b.priorityTarget(tower);
            float radius = Battle.range(tower.type, tower.level);
            c.drawCircle(tower.x, tower.y, radius, fill(0x193cc2ab));
            if(tower.level<Battle.MAX_LEVEL)
                roadReach(c,b.stage,tower.x,tower.y,Battle.range(tower.type,tower.level+1),true);
            roadReach(c,b.stage,tower.x,tower.y,radius,false);
            c.drawCircle(tower.x, tower.y, radius, stroke(0x96274642, 2.6f));
            c.drawCircle(tower.x, tower.y, radius, stroke(0xd4b3f4d6, 1.1f));
            if(tower.type==Battle.CAMP) {
                c.drawLine(tower.x,tower.y,tower.aimX,tower.aimY,stroke(0xee204a43,3));
                c.drawLine(tower.x,tower.y,tower.aimX,tower.aimY,stroke(0xff96ffc9,1.45f));
                campFlag(c,tower.aimX,tower.aimY,true);
            }
            if(tower.level<Battle.MAX_LEVEL) {
                Paint outline=stroke(0xe770492c,3);
                outline.setPathEffect(nextRangeDash);
                float nextRadius=Battle.range(tower.type,tower.level+1);
                c.drawCircle(tower.x,tower.y,nextRadius,outline);
                c.drawCircle(tower.x,tower.y,nextRadius,stroke(0xffffdc89,1.4f));
                outline.setPathEffect(null);
            }
        }
        if(marked!=null) {
            Battle.Tower t=b.towers[selectedPad];
            c.drawLine(t.x,t.y,marked.x,marked.y,stroke(0xaa413526,2.8f));
            c.drawLine(t.x,t.y,marked.x,marked.y,stroke(0xfff6cb78,1.2f));
        }
        if (b.phase == Battle.Phase.PREP) for(int i=0;i<b.stage.roads.length;i++)
            if(scoutRoutes==0 || (scoutRoutes&(1<<i))!=0)approach(c,b,scoutRoutes!=0,i);
        boolean canBuild=b.canAffordSite();
        for (int i = 0; i < b.towers.length; i++) {
            float[] xy = b.stage.pads[i];
            pad(c, xy[0], xy[1], b.towers[i] == null, i == selectedPad,(i+stage)%3,canBuild);
        }
        if(proposal) {
            // Keep the + visible and draw below the moving units. A long press never builds.
            float[] plot=b.stage.pads[selectedPad];
            imagePaint.setAlpha(174);
            groundedPiece(c,towerPiece(previewType,1),plot[0],plot[1]-10,64,58);
            imagePaint.setAlpha(255);
        }
        if(b.hero!=previewingHero)waypoint(c,b.hero,false);
        if(b.ally!=null && b.ally!=previewingHero)waypoint(c,b.ally,true);
        Battle.Enemy chief=b.boss();
        if(b.stageIndex==0)for(int i=0;i<b.enemies.size();i++) {
            Battle.Enemy standard=b.enemies.get(i);
            if(!b.standardRaised(standard))continue;
            c.drawCircle(standard.x,standard.y,Battle.AURA_RADIUS,fill(0x19ffbe39));
            c.drawCircle(standard.x,standard.y,Battle.AURA_RADIUS,stroke(0xa6c34b25,1.25f));
        }
        if(chief!=null && chief.muted<=0 && b.lord==Battle.Lord.WATER) {
            float wave=1-chief.healing/Battle.HEAL_PERIOD;
            float range=Battle.HEAL_RANGE;
            c.drawCircle(chief.x,chief.y,range,fill(0x1441dfef));
            c.drawCircle(chief.x,chief.y,range,stroke(0xad135482,1.3f));
            c.drawCircle(chief.x,chief.y,range*wave,stroke(0xcb06496d,3.6f));
            c.drawCircle(chief.x,chief.y,range*wave,stroke(0xee85fff8,2.1f));
        } else if(chief!=null && chief.muted<=0 && (b.stageIndex==2 || b.lord==Battle.Lord.BOAR && b.charging(chief))) {
            float beat=chief.age*2%1;
            c.drawCircle(chief.x,chief.y,Battle.ENEMY_DRUM_RADIUS,fill(0x0c832e37));
            c.drawCircle(chief.x,chief.y,Battle.ENEMY_DRUM_RADIUS,stroke(0x9acd473f,1.6f));
            c.drawCircle(chief.x,chief.y,Battle.ENEMY_DRUM_RADIUS*beat,stroke(((int)(160*(1-beat))<<24)|0xff6656,2.2f));
        }
        if(b.drumTime>0) {
            float radius=Battle.DRUM_RADIUS;
            Battle.Hero drummer=b.drummer();
            c.drawCircle(drummer.x,drummer.y,radius,fill(0x0dffbc57));
            c.drawCircle(drummer.x,drummer.y,radius,stroke(0x97ffcf63,1.7f));
        }
        entityCount = bars = 0;
        for(int i=0;i<b.effects.size();i++) {
            Battle.Effect fx=b.effects.get(i);
            if(fx.ground())effect(c,fx);
            if(fx.fallen!=null && fx.fallProgress()<1)entity(5,i,fx.y);
        }
        float[] exit = b.stage.path[b.stage.path.length-1];
        entity(0, 0, exit[1]+6);
        if(b.wagon!=null && !b.wagon.arrived)entity(6,0,b.wagon.y+12);
        for (int i = 0; i < b.towers.length; i++) if (b.towers[i] != null) entity(1, i, b.towers[i].y);
        for (int i = 0; i < b.enemies.size(); i++) {
            Battle.Enemy e=b.enemies.get(i);
            // Keep defenders' last opportunity to intervene visible in front of the gate.
            float depth=e.toGate()<62 ? Math.max(e.y,exit[1]+7) : e.y;
            entity(2,i,depth+(e.kind==3?13:0));
        }
        // A figure crowding the same strip of road must not bury the commander's face.
        // Bias the draw order only, never the actual feet, target or attack range.
        entity(3,0,b.hero.y+22);
        if(b.ally!=null)entity(3,1,b.ally.y+22);
        for(int i=0;i<b.guards.size();i++) entity(4,i,b.guards.get(i).y);
        for (int i = 0; i < entityCount; i++) switch (entityKind[i]) {
            case 0: gate(c, exit[0], exit[1], b); break;
            case 1: {
                int plot=entityIndex[i];
                Battle.Tower t=b.towers[plot];
                tower(c,t,plot==selectedPad);
                if(t.type!=Battle.CAMP) {
                    int speed=b.rhythm(t.x,t.y,t);
                    boolean proposed=proposal && previewType==Battle.RESONANCE;
                    if(proposed) {
                        float[] a=b.stage.pads[selectedPad];
                        proposed=length(a[0]-t.x,a[1]-t.y)<=Battle.range(Battle.RESONANCE,1);
                    }
                    if(speed>0 || proposed)signs().stamp(c,14,t.x+20,t.y-25-(b.time*6%5),15,proposed?.80f:1f);
                }
                // Keep the light-pool lantern, level pips and upgrade badge on separate parts of the base.
                if(selectedPad<0 && scoutRoutes==0 && previewingHero==null && b.upgradeReady(plot))
                    groundedPiece(c,PROMOTION,t.x-19,t.y+8,19,19);
                break;
            }
            case 2: enemy(c, b.enemies.get(entityIndex[i]), b); break;
            case 3: hero(c,b,entityIndex[i]==0?b.hero:b.ally); break;
            case 4: guard(c,b.guards.get(entityIndex[i])); break;
            case 5: falling(c,b.effects.get(entityIndex[i]),b.stageIndex); break;
            case 6: wagon(c,b); break;
        }
        for(int i=0;i<b.effects.size();i++) {
            Battle.Effect fx=b.effects.get(i);
            if(!fx.ground())effect(c,fx);
        }
        if(b.aidTime>0 && b.aid==Battle.Aid.HORN) {
            float lift=(3-b.aidTime)*14%9;
            for(Battle.Tower t:b.towers) if(t!=null && t.type!=Battle.CAMP)
                talents.stamp(c,5,t.x-17,t.y-32-lift,16,.92f);
            talents.stamp(c,5,b.hero.x-15,b.hero.y-40-lift,14,.92f);
            if(b.ally!=null)talents.stamp(c,5,b.ally.x-15,b.ally.y-40-lift,14,.92f);
        }
        if(b.drumTime>0) {
            float lift=(2-b.drumTime)*11%9;
            for(Battle.Tower t:b.towers)if(t!=null && t.type!=Battle.CAMP && b.inspired(t.x,t.y))
                talents.stamp(c,5,t.x+22,t.y-31-lift,18,.96f);
            for(Battle.Guard g:b.guards)if(b.inspired(g.x,g.y))
                talents.stamp(c,5,g.x+8,g.y-27-lift,11,.96f);
        }
        if(marked!=null) {
            float radius=marked.kind==3?19:14;
            dst.set(marked.x-radius,marked.y-7,marked.x+radius,marked.y+6);
            for(int pass=0;pass<2;pass++) {
                Paint outline=pass==0?stroke(INK,4):stroke(0xffffd779,2);
                c.drawArc(dst,-70,140,false,outline);
                c.drawArc(dst,110,140,false,outline);
            }
        }
        if(b.mode==Battle.Mode.NIGHT)for(Battle.Tower tower:b.towers) {
            if(tower==null || tower.type==Battle.CAMP || !b.lit(tower.x,tower.y))continue;
            lantern(c,tower.x+21,tower.y-6,b.time,14);
        }
        // Reserve both command markers before packing health bars on top of the effects.
        reserveOfficer(b.hero);
        if(b.ally!=null)reserveOfficer(b.ally);
        if(b.wagon!=null && !b.wagon.arrived)cargoBar(c,b);
        Battle.Enemy focus=b.focused();
        if(focus!=null)focusMark(c,b,focus);
        for(int i=0;i<b.enemies.size();i++) {
            Battle.Enemy e=b.enemies.get(i);
            if(e!=focus)enemyStatus(c,e,b.stageIndex);
        }
        for (Battle.Guard guard:b.guards) {
            float x=guard.x-6,y=guard.y-32;
            if(b.rhythm(guard.x,guard.y,null)>0)signs().stamp(c,14,x+15,y,11,.95f);
            c.drawLine(x,y+4,x,y-7,stroke(INK,2));
            tri(c,x-1,y-8,x+9,y-6,x-1,y,INK);
            boolean lit=b.lit(guard.x,guard.y);
            tri(c,x+1,y-6,x+6,y-5,x+1,y-2,lit?0xffffda62:JADE);
            if(lit)diamond(c,x+3,y-5,2,2,0xffffec8b);
        }
        crown(c,b.hero,JADE);
        if(b.ally!=null)crown(c,b.ally,GOLD);
    }
    private void reserveOfficer(Battle.Hero hero) {
        float y=hero.y-(hero.type==1?56:52);
        barX[bars]=hero.x; barY[bars]=y-2; barRadius[bars++]=6;
        barX[bars]=hero.x; barY[bars]=y+3; barRadius[bars++]=6;
    }
    private void crown(Canvas c,Battle.Hero hero,int ink) {
        float y=hero.y-(hero.type==1?56:52);
        diamond(c,hero.x,y,6,5,0xff203e3b);
        diamond(c,hero.x,y,4,3,ink);
    }

    /** Mark each unit the active signal will hit using the simulation's live radius check. */
    public void signalTargets(Canvas c, Battle b, float worldX, float worldY) {
        for (int i=0;i<b.enemies.size();i++) {
            Battle.Enemy e=b.enemies.get(i);
            if (!b.signalCanHit(worldX,worldY,e)) continue;
            float radius=e.kind==3?18:12;
            dst.set(e.x-radius,e.y-5,e.x+radius,e.y+5);
            for (int pass=0;pass<2;pass++) {
                Paint brackets=pass==0 ? stroke(0xff543526,3.4f) : stroke(signalColor(b.signal()),1.6f);
                c.drawArc(dst,-61,122,false,brackets);
                c.drawArc(dst,119,122,false,brackets);
            }
        }
    }

    // The camera looks down on the pass. Sort feet, not sprite centres, to preserve overlapping silhouettes.
    private void entity(int kind, int index, float y) {
        if (entityCount == entityKind.length) {
            entityKind = Arrays.copyOf(entityKind, entityCount*2);
            entityIndex = Arrays.copyOf(entityIndex, entityCount*2);
            entityY = Arrays.copyOf(entityY, entityCount*2);
        }
        int j = entityCount++;
        while (j > 0 && entityY[j-1] > y) {
            entityKind[j] = entityKind[j-1]; entityIndex[j] = entityIndex[j-1]; entityY[j] = entityY[j-1]; j--;
        }
        entityKind[j] = kind; entityIndex[j] = index; entityY[j] = y;
    }

    private Bitmap landscape(Battle.Stage stage, int chapter, Bitmap painting) {
        // Cache terrain, shore, tracks and details just once, at a resolution suitable for a phone GPU.
        Bitmap ground = Bitmap.createBitmap(Math.round(PAINTED_WORLD.width()*1.5f),
                Math.round(PAINTED_WORLD.height()*1.5f), Bitmap.Config.ARGB_8888);
        ground.setHasAlpha(false);
        Canvas c = new Canvas(ground); c.scale(1.5f, 1.5f); c.translate(-PAINTED_WORLD.left,-PAINTED_WORLD.top);
        int[] colours = INKS[chapter];
        boolean hasPainting = painting!=null;
        if (hasPainting) {
            c.drawBitmap(painting,null,PAINTED_WORLD,imagePaint);
            c.drawRect(PAINTED_WORLD,fill(CHAPTER_WASH[chapter]));
        } else {
            c.drawColor(colours[0]);
            p.setShader(new LinearGradient(0, 0, W*.65f, H, colours[1], colours[0], Shader.TileMode.CLAMP));
            c.drawRect(0, 0, W, H, fill(0xffffffff)); p.setShader(null);
            drawFoothills(c, chapter);
        }
        Random rng = new Random(6500L + chapter);
        if (!hasPainting) {
            int col = (colours[3] & 0xffffff) | 0x6b000000;
            for (int i=0;i<480;i++) {
                float x = rng.nextFloat()*W, y = rng.nextFloat()*H;
                float len = 2+rng.nextFloat()*3;
                tri(c,x-2.4f,y-len,x,y,x-1.6f,y,col);
                tri(c,x+.7f,y,x+3.8f,y-len*.78f,x+2.1f,y,col);
            }
            geography(c,chapter);
            if (chapter==2) river(c,rng);
        }
        for(Battle.Road lane:stage.roads)road(c,lane.path,chapter,rng);
        if (chapter == 2) crossings(c, stage.path,RIVER);
        if (chapter == 6) {
            crossings(c,stage.path,ISLAND_WEST);
            crossings(c,stage.path,ISLAND_EAST);
        }
        if(chapter<LANDMARKS.length) for(int[] site:LANDMARKS[chapter]) {
            if(!ready(SCENERY+site[0])) continue;
            float x=site[1],y=site[2],w=site[3];
            c.drawOval(x-w*.39f,y-w*.07f,x+w*.44f,y+w*.022f,fill(0x39443f29));
            groundedPiece(c,SCENERY+site[0],x,y,w,site[4]);
        }
        if(stage.roads.length>1 && chapter<12) {
            if(landmarkArt==null)landmarkArt=new Sheet(assets,"landmarks",3,4);
            int front=chapter%Battle.STAGES.length;
            for(int[] item:SCENES[front]) {
                float x=item[1],y=item[2],r=item[3]*.45f;
                c.drawOval(x-r,y-r*.22f,x+r,y+r*.03f,fill(0x4d251f29));
                landmarkArt.stamp(c,item[0]*4+front,x,y,item[3],1);
            }
        }
        float[] exit=stage.path[stage.path.length-1];
        int season=chapter==11 || chapter>=20?3:(chapter==7 || chapter==15)?2:chapter==3 || chapter==4 || chapter==10?1:0;
        if(chapter<12 || chapter>=16) walls.stamp(c,season,Math.min(exit[0],GATE_CENTER_LIMIT)+55,exit[1]+49,165,1);
        paintVerge(c,chapter);
        c.drawRect(PAINTED_WORLD, edgeShade);
        return ground;
    }

    private static int vergeSeason(int chapter) {
        if(chapter==7 || chapter==15)return 2;
        if(chapter==11 || chapter>=20)return 3;
        return chapter==4 || chapter==10 || chapter==3 || chapter==13 || chapter==14 || chapter==19?0:1;
    }
    private void paintVerge(Canvas c,int chapter) {
        // Only the finished terrain tile survives a scene change.
        Sheet[] art=new Sheet[VERGE_ART.length];
        boolean moon=chapter==11 || chapter>=20;
        int season=vergeSeason(chapter);
        Paint shade=new Paint(Paint.ANTI_ALIAS_FLAG);
        shade.setShader(new RadialGradient(0,0,1,moon?0xa3131735:season==2?0x9c394b73:0x993d381d,
                moon?0x00131735:0x003d381d,Shader.TileMode.CLAMP));
        for(int[] spot:VERGES[chapter]) {
            int index=spot[0]/12,cell=spot[0]%12;
            if(art[index]==null)art[index]=new Sheet(assets,VERGE_ART[index],3,4);
            float x=spot[1],y=spot[2],w=spot[3],r=w*.5f;
            // Cast shadow follows the ground. A smaller pool anchors the illustrated foot.
            c.save(); c.translate(x+w*.08f,y-w*.085f);
            c.rotate(4); c.scale(w*.64f,w*.173f); c.drawCircle(0,0,1,shade);
            c.restore();
            c.save(); c.translate(x,y-w*.058f);
            c.scale(w*.48f,w*.089f); c.drawCircle(0,0,1,shade);
            c.restore();
            c.save(); c.translate(x,y);
            if(((spot[1]+chapter)%5)<2)c.scale(-1,1);
            art[index].stamp(c,cell,0,0,w,.98f);
            // Break the cutout's baseline without encroaching on the road or the nearest pad.
            if(spot[0]!=21 && spot[0]!=18 && w>=55) {
                float tuft=w*(cell%2==0?.23f:.18f);
                trailEdges.stamp(c,season+(spot[2]%3==0?8:0),r*.61f,1.5f,tuft,.87f);
            }
            c.restore();
        }
    }

    private void drawFoothills(Canvas c, int ch) {
        Random rng = new Random(4816+ch);
        for (int i = 0; i < 3; i++) {
            brush.reset(); brush.moveTo(-20,-5); brush.lineTo(-20,31+i*7);
            for (int x = 0; x <= W+50; x += 35) {
                brush.lineTo(x, 15+i*8+15*rng.nextFloat()+9*(float)Math.sin(x*.012+i));
            }
            brush.lineTo(W+50,-5); brush.close(); c.drawPath(brush, fill(0x43436056));
        }
        for (int i=0; i<75;i++) {
            float x=rng.nextFloat()*W, y=i%2==0 ? 20+rng.nextFloat()*39 : 448+rng.nextFloat()*44;
            float sz=7+rng.nextFloat()*11;
            c.drawOval(x-sz*.65f, y-3, x+sz*.75f, y+2, fill(0x36434c45));
            c.drawLine(x,y,x-1,y-sz,stroke(0xff666754,1.7f));
            tri(c,x-sz*.65f,y-3,x,y-sz*1.55f,x+sz*.65f,y-4,0xff546e60);
            tri(c,x-sz*.5f,y-sz*.55f,x,y-sz*1.65f,x+sz*.33f,y-sz*.67f,0xff71907b);
        }
    }

    private void geography(Canvas c, int chapter) {
        switch (chapter) {
            case 0: // Clay jars and a furrowed field beside the southern supply road.
                c.save(); c.translate(89, 354); c.rotate(-7);
                for (int i=0; i<6; i++) {
                    float x=i*8;
                    c.drawLine(x,0,x+16,23,stroke(0x766c6950,2.7f));
                    c.drawLine(x+2,1,x+17,22,stroke(0x78cdbe89,1.2f));
                }
                c.restore();
                for (int i=0; i<3; i++) {
                    float x=88+i*6, y=346-(i%2)*3;
                    c.drawOval(x-2.7f,y-6,x+2.7f,y,fill(0xff97765b));
                    c.drawLine(x-1.5f,y-5.6f,x+1.5f,y-5.6f,stroke(0xff5a584a,1.2f));
                }
                break;
            case 1: // Broken granite teeth and the exposed line of the ridge.
                for (int i=0; i<8; i++) {
                    float x=475+i*12, y=405+(float)Math.sin(i*.65)*8, h=9+(i*11)%21;
                    tri(c,x-9,y,x+1,y-h,x+13,y-1,0xcc757d70);
                    tri(c,x-9,y,x+1,y-h,x-1,y-3,0xd5b0b3a0);
                    c.drawLine(x+1,y-h,x-1,y-4,stroke(0xaae3dac1,1));
                }
                break;
            case 2: // Reeds along the eastern floodbank.
                for (int i=0; i<13; i++) {
                    float x=598+i*2.9f, y=371+i*1.6f, h=4+i%4;
                    c.drawLine(x,y,x-2,y-h,stroke(0x996c7a60,1.2f));
                    c.drawLine(x,y,x+2,y-h*.8f,p);
                }
                break;
            case 3: // A stone outwork in front of the last gate.
                c.save(); c.translate(891,369);c.rotate(-18);
                for(int row=0;row<3;row++) for(int i=0;i<6;i++) {
                    float x=i*7-(row%2)*3, y=-row*4;
                    c.drawRoundRect(x,y-3.6f,x+6.8f,y,1,1,fill((row+i)%2==0?0xd8797b69:0xdc8a8a74));
                    c.drawLine(x+1,y-3,x+4.8f,y-3,stroke(0x80cfc8a8,.8f));
                }
                c.restore();
                break;
            default: break;
        }
    }

    private void road(Canvas c, float[][] points, int chapter, Random rng) {
        Path path=new Path();
        path.moveTo(points[0][0]>W*.5f?PAINTED_WORLD.right+8:PAINTED_WORLD.left-8,points[0][1]);
        // Tuck only the painted end under the doorway. The simulation retains the full breach distance.
        for(int i=0;i<points.length-1;i++) path.lineTo(points[i][0],points[i][1]);
        float[] exit=points[points.length-1];
        path.lineTo(Math.min(exit[0],GATE_CENTER_LIMIT),exit[1]);
        PathMeasure road=new PathMeasure(path,false);
        int steps=(int)Math.ceil(road.getLength()/5f);
        float[] here=new float[2], tangent=new float[2];
        float[] left=new float[2*(steps+1)],right=new float[left.length];
        for(int i=0;i<=steps;i++){
            float d=i*road.getLength()/steps;
            road.getPosTan(d,here,tangent);
            float fade=Math.min(1,Math.min(d,road.getLength()-d)/42);
            float wear=rng.nextFloat()*1.4f-.7f;
            float a=20+fade*(float)(2.4*Math.sin(d*.023+chapter)+1.1*Math.sin(d*.073)+wear);
            float b=20+fade*(float)(2.6*Math.sin(d*.031+1.4)+1.3*Math.sin(d*.068+2)-wear);
            float taper=.22f+.78f*Math.min(1,(road.getLength()-d)/36);
            a*=taper; b*=taper;
            left[i*2]=here[0]-tangent[1]*a; left[i*2+1]=here[1]+tangent[0]*a;
            right[i*2]=here[0]+tangent[1]*b; right[i*2+1]=here[1]-tangent[0]*b;
        }
        Path bank=new Path(); bank.moveTo(left[0],left[1]);
        for(int i=1;i<=steps;i++) bank.lineTo(left[i*2],left[i*2+1]);
        for(int i=steps;i>=0;i--) bank.lineTo(right[i*2],right[i*2+1]);
        bank.close();
        // At hairpins the inner offset can fold over itself. Join the whole roadbed
        // before outlining so the bend is seamless, keeping the gate end tapered.
        Path middle=new Path(),bed=new Path();
        road.getSegment(0,Math.max(0,road.getLength()-36),middle,true);
        if(stroke(0xff000000,34).getFillPath(middle,bed))bank.op(bed,Path.Op.UNION);
        // The wider strokes sit below the road. They preserve the outline on sunlit grass and dark cobbles.
        int season=vergeSeason(chapter);
        boolean snow=season==2,night=season==3;
        int rim=snow?0x24405085:night?0x29151b43:season==1?0x21364b1c:0x20622e15;
        c.drawPath(bank,stroke(rim,12));
        c.drawPath(bank,stroke(rim,6));
        Path shoulder=new Path(bank);
        shoulder.offset(0,2.2f); shoulder.op(bank,Path.Op.DIFFERENCE);
        c.drawPath(shoulder,fill(snow?0x865d72a7:night?0xaa202547:0x95705434));
        c.drawPath(bank,fill(trailColour(chapter)));
        c.drawPath(bank,stroke(snow?0x98536190:night?0xb02e3054:0x76513520,1.25f));
        int clipped=c.save(); c.clipPath(bank);
        c.drawPath(bank,stroke(snow?0x4d5967a8:night?0x3d575283:0x36a06437,6.5f));
        c.drawPath(path,stroke(snow?0x28eff7ff:night?0x23eee0ff:0x21ffebbf,24));
        for(float d=7;d<road.getLength()-8;d+=4+rng.nextFloat()*7) {
            road.getPosTan(d,here,tangent);
            float normal=(rng.nextBoolean()?1:-1)*(6+rng.nextFloat()*14);
            float x=here[0]-tangent[1]*normal,y=here[1]+tangent[0]*normal;
            float r=1.2f+rng.nextFloat()*2;
            c.drawOval(x-r,y-r*.35f,x+r,y+r*.35f,fill(snow?0x55396295:night?0x49484978:0x4598623c));
            c.drawLine(x-r*.8f,y,x+r*.27f,y-.7f,stroke(0x80f9e2ae,.8f));
            if(rng.nextBoolean()) c.drawCircle(x+r+1,y+1,.75f,fill(0x706b4e39));
        }
        // Scattered stonework follows the surveyed road. Leave the middle clear for units.
        Random stones=new Random(chapter*37L+(long)points[0][0]);
        int row=snow || night?8:chapter==4 || chapter==12 || chapter==14?4:0;
        for(float d=58;d<road.getLength()-59;d+=39+stones.nextFloat()*55) {
            road.getPosTan(d,here,tangent);
            if(chapter==2 && here[0]>505 && here[0]<657)continue;
            if(chapter==6 && (Math.abs(here[0]-372)<68 || Math.abs(here[0]-657)<68))continue;
            float offset=(stones.nextBoolean()?1:-1)*(9+5*stones.nextFloat());
            int kind=row+stones.nextInt(4);
            c.save();
            c.translate(here[0]-offset*tangent[1],here[1]+offset*tangent[0]);
            c.rotate((float)Math.toDegrees(Math.atan2(tangent[1],tangent[0]))+stones.nextFloat()*10-5);
            c.scale(1,.62f);
            float width=18+stones.nextFloat()*14;
            paving.stamp(c,kind,0,width*.35f,width,.61f+stones.nextFloat()*.24f);
            c.restore();
        }
        c.restoreToCount(clipped);
        // Match the perimeter painting. Keep the middle of the route free for soldiers.
        for(float d=31;d<road.getLength()-70;d+=34+rng.nextFloat()*(night?54:43)) {
            road.getPosTan(d,here,tangent);
            // The Salsu crossing uses a continuous plank surface.
            if(chapter==2 && here[0]>517 && here[0]<650) continue;
            if(chapter==6 && (Math.abs(here[0]-372)<60 || Math.abs(here[0]-657)<60)) continue;
            float n=rng.nextBoolean()?1:-1;
            float side=24+rng.nextFloat()*6;
            float x=here[0]-tangent[1]*n*side,y=here[1]+tangent[0]*n*side;
            boolean crowded=false;
            for(float[] pad:Battle.map(chapter).pads)
                if(Math.abs(x-pad[0])<39 && Math.abs(y-pad[1])<22) { crowded=true; break; }
            if(crowded || rng.nextInt(season==3?2:4)==0) {
                float size=18+rng.nextFloat()*13;
                c.save(); c.translate(here[0]-tangent[1]*n*11,here[1]+tangent[0]*n*11);
                c.rotate((float)Math.toDegrees(Math.atan2(tangent[1],tangent[0])));
                c.scale(1,.75f);
                trailEdges.stamp(c,4+season,0,size*.21f,size,season==2?.48f:.32f);
                c.restore();
            } else {
                float width=15+rng.nextFloat()*13;
                c.drawOval(x-width*.46f,y-1,x+width*.52f,y+2,fill(season>=2?0x55454160:0x503c4224));
                c.save(); c.translate(x,y+3);
                if(rng.nextBoolean()) c.scale(-1,1);
                if(season<2 && rng.nextInt(3)==0)roadside.stamp(c,1+rng.nextInt(2),0,0,width,.96f);
                else trailEdges.stamp(c,season+(rng.nextBoolean()?8:0),0,0,width,.93f);
                c.restore();
            }
        }
        for(float d=29;d<road.getLength()-56;) {
            float last=Math.min(d+30+rng.nextFloat()*41,road.getLength()-9);
            float offset=(rng.nextBoolean()?1:-1)*(4+rng.nextFloat()*9);
            float depth=1.7f+rng.nextFloat()*2.1f;
            int slices=(int)Math.ceil((last-d)/8);
            brush.reset();
            for(int side=1;side>=-1;side-=2) {
                for(int i=0;i<=slices;i++) {
                    float t=(side==1?i:slices-i)/(float)slices;
                    road.getPosTan(d+(last-d)*t,here,tangent);
                    float taper=(float)Math.sin(Math.PI*t), n=offset+taper*(side*depth+2*t-1);
                    float x=here[0]-tangent[1]*n, y=here[1]+tangent[0]*n;
                    if (side==1 && i==0) brush.moveTo(x,y); else brush.lineTo(x,y);
                }
            }
            brush.close();
            c.drawPath(brush,fill(snow || night?(rng.nextBoolean()?0x365877b0:0x509bd5ef):
                    rng.nextBoolean()?0x3aba8757:0x49fae1a9));
            d=last+18+rng.nextFloat()*26;
        }
        for (float d=43; d<road.getLength()-26; d+=57+rng.nextFloat()*62) {
            road.getPosTan(d,here,tangent);
            float side=rng.nextBoolean()?1:-1;
            c.save(); c.translate(here[0],here[1]);
            c.rotate((float)Math.toDegrees(Math.atan2(tangent[1],tangent[0])));
            c.scale(1,side);
            brush.reset(); brush.moveTo(-8,15); brush.quadTo(-2,15.5f,5,13.5f);
            c.drawPath(brush,stroke(0x477a5b3b,1.3f));
            if (rng.nextBoolean()) {
                tri(c,-4,19,1,16,5,18.7f,0xad8b7e5c);
                c.drawLine(-3,18.6f,.5f,16.8f,stroke(0xafeee0b1,1.1f));
            }
            c.restore();
        }
    }

    private Path roundedPath(float[][] points, float round, boolean extend) {
        Path path = new Path(); int n = points.length;
        float[] a = points[0], z = points[n-1];
        path.moveTo(extend ? -8 : a[0], a[1]); path.lineTo(a[0],a[1]);
        for (int i=1; i<n-1; i++) {
            float[] prev=points[i-1], cur=points[i], next=points[i+1];
            float before=Math.min(.49f,round/length(prev[0]-cur[0],prev[1]-cur[1]));
            float after=Math.min(.49f,round/length(next[0]-cur[0],next[1]-cur[1]));
            path.lineTo(cur[0]+(prev[0]-cur[0])*before, cur[1]+(prev[1]-cur[1])*before);
            path.quadTo(cur[0],cur[1],cur[0]+(next[0]-cur[0])*after,cur[1]+(next[1]-cur[1])*after);
        }
        path.lineTo(z[0],z[1]); if (extend) path.lineTo(W+8,z[1]);
        return path;
    }

    private void river(Canvas c, Random rng) {
        Path path=roundedPath(RIVER,38,false);
        c.drawPath(path,stroke(0xb497a588,49)); c.drawPath(path,stroke(0xff739e95,43));
        c.drawPath(path,stroke(0xff84b0a9,33));
        for (int i=1; i<RIVER.length; i++) {
            float[] a=RIVER[i-1], b=RIVER[i];
            for(int j=0;j<12;j++) {
                float t=rng.nextFloat(), x=a[0]+(b[0]-a[0])*t+(rng.nextFloat()-.5f)*31;
                float y=a[1]+(b[1]-a[1])*t;
                c.drawLine(x-2,y,x+2+rng.nextFloat()*5,y,stroke(0x92dddfbc,1.2f));
            }
        }
    }

    private void crossings(Canvas c, float[][] road,float[][] river) {
        for (int i=1; i<road.length; i++) for(int j=1; j<river.length;j++) {
            float[] a=road[i-1], b=road[i], u=river[j-1], v=river[j];
            float ax=b[0]-a[0], ay=b[1]-a[1], bx=v[0]-u[0], by=v[1]-u[1];
            float denominator=ax*by-ay*bx;
            if(Math.abs(denominator)<.01f) continue;
            float ox=u[0]-a[0], oy=u[1]-a[1];
            float t=(ox*by-oy*bx)/denominator, s=(ox*ay-oy*ax)/denominator;
            if(t<0||t>1||s<0||s>1) continue;
            c.save(); c.translate(a[0]+t*ax,a[1]+t*ay); c.rotate((float)Math.toDegrees(Math.atan2(ay,ax)));
            c.drawOval(-52,1,52,25,fill(0x58302820));
            roadside.stamp(c,0,0,24,103,1);
            c.restore();
        }
    }

    private void lightPool(Canvas c,Battle.Hero h,boolean ally,boolean showRange) {
        c.save();
        c.translate(h.x,h.y);
        c.drawCircle(0,0,LIGHT,pool);
        if(showRange || h.moving())c.drawCircle(0,0,LIGHT,stroke(ally?0xb8ffda79:0xad8aefe3,1.5f));
        c.restore();
    }
    private void lantern(Canvas c,float x,float y,float time,float size) {
        float t=time*2+x;
        y+=1.3f*(float)Math.sin(t);
        c.save(); c.translate(x,y-size*.75f);
        c.drawCircle(0,0,18,glow);
        for(int i=0;i<3;i++) {
            float u=(time*.74f+x*.16f+i/3f)%1;
            c.drawCircle((float)Math.sin(t+i*9)*5,-u*22f,1.4f-u,fill(((int)(238*(1-u))<<24)|0xfff799));
        }
        c.restore();
        journey.stamp(c,8,x,y,size,1);
    }
    private void wagon(Canvas c,Battle b) {
        Battle.Wagon w=b.wagon;
        int pose=b.phase==Battle.Phase.PREP?0:((int)(w.progress/7))%4;
        c.save();
        c.translate(w.x,w.y);
        c.scale(w.facing,1);
        c.drawOval(-27,-5,27,5,fill(0x673e2a26));
        journey.stamp(c,(w.cargo<2?4:0)+pose,0,2,54,1);
        c.restore();
    }
    private void cargoBar(Canvas c,Battle b) {
        Battle.Wagon w=b.wagon;
        float x=w.x,top=separateBar(x,w.y-49,19,false);
        int rim=w.threatened?0xffff753b:w.covered(b)?JADE:GOLD;
        c.drawRoundRect(x-19,top-6,x+19,top+6,4,4,fill(INK));
        c.drawRoundRect(x-19,top-6,x+19,top+6,4,4,stroke(rim,1.5f));
        for(int i=0;i<Battle.CARGO_PER_WAVE;i++) {
            float left=x+(i-1)*11;
            if(i<w.cargo)journey.stamp(c,10,left,top+4,10,1);
            else c.drawCircle(left,top,2.4f,fill(0xff667781));
        }
        if(w.exposed>0 && w.cargo>0)
            c.drawLine(x-17,top+5,x-17+34*w.exposed/1.15f,top+5,stroke(0xffff613f,2.1f));
    }
    private void atmosphere(Canvas c,Battle b) {
        int stage=b.mapIndex();
        float t=b.time;
        for(int lane=0;lane<b.stage.roads.length;lane++) {
            float[] from=b.stage.roads[lane].path[0];
            standard(c,from[0],from[1]-20,b.stageIndex,t+lane*.31f);
        }
        if(stage==2) ripples(c,t,RIVER,305);
        if(stage==6) {
            ripples(c,t,ISLAND_WEST,128);
            ripples(c,t+1.62f,ISLAND_EAST,336);
        }
        if(stage==11 || stage==9 || stage>=20) {
            for(int i=0;i<24;i++) {
                float x=i*139%997+5*(float)Math.sin(t*1.15f+i);
                float y=i*71%470+9*(float)Math.cos(t*.76f+i*5);
                float light=.5f+.5f*(float)Math.cos(t*2+i*3);
                c.drawCircle(x,y,3+light*1.7f,fill(((int)(light*55)<<24)|0xffca6b));
                c.drawCircle(x,y,1.3f,fill(((int)(light*215)<<24)|0xffef98));
            }
            return;
        }
        if(stage==7 || stage==15) {
            for(int i=0;i<64;i++) {
                float x=(i*187+t*(14+i%7))%1190-110;
                float y=(i*91+t*(28+(i%4)*7))%532-32;
                c.drawCircle(x,y,.75f+(i%3)*.38f,fill(0xd5fafcff));
            }
            return;
        }
        for(int i=0;i<7;i++) {
            float q=(t*.16f+i*.171f)%1;
            float x=35+(i*251)%881+q*103+(float)Math.sin(t*1.7+i*1.4)*8;
            float y=(i*173+stage*125)%415+q*59+(float)Math.cos(t*2.1+i)*5;
            int alpha=(int)(190*Math.min(1,Math.min(q,1-q)*6));
            int color=stage==3 || stage==4 || stage==13?0xff7536:stage==5 || stage==12 || stage==16?0xffafc3:stage==1?0xb2d25d:stage==2?0xf8cf78:0xffe794;
            c.save(); c.translate(x,y); c.rotate(32*(float)Math.sin(2*t+i));
            tri(c,-4,0,3,-1,1,1.5f,(alpha<<24)|color); c.restore();
        }
    }

    private void ripples(Canvas c,float t,float[][] river,float bridgeY) {
        for(int i=0;i<13;i++) {
            float y=(t*19+45*i)%510-15;
            if(Math.abs(y-bridgeY)<31) continue;
            int j=1;
            while(j<river.length-1 && river[j][1]<y) j++;
            float[] a=river[j-1],z=river[j];
            float x=a[0]+(z[0]-a[0])*(y-a[1])/(z[1]-a[1])+(i%3-1)*6;
            float w=1+(float)Math.pow(Math.sin(t*2+i),2)*4;
            c.drawArc(x-w,y-1,x+w,y+2,5,152,false,stroke(0xaffeefcc,1));
        }
    }

    private void standard(Canvas c,float entry,float y,int front,float time) {
        // The pole marks the edge of the entrance. Cloth always waves inwards.
        int phase=(int)(time*6.6f)%4;
        boolean east=entry>W*.5f;
        float x=entry+(east?-10:10);
        c.save();
        c.translate(x,y);
        if(east)c.scale(-1,1);
        c.drawOval(-7,-2,10,2,fill(0x63342820));
        standards.stamp(c,front*4+phase,13,1,32,1);
        c.restore();
    }

    private void approach(Canvas c, Battle b, boolean scouting,int lane) {
        Battle.Road road=b.stage.roads[lane];
        float[] lens=road.ends;
        float[][] path=road.path;
        float end=scouting ? road.pathLength-34 : 110;
        boolean chief=b.nextBossRoad()==lane && b.mode.paired();
        float spacing=scouting ? 56 : 32;
        int j=1;
        for(float d=8+(b.time*20)%spacing; d<end; d+=spacing) {
            while (j<lens.length-1 && lens[j]<d) j++;
            float[] a=path[j-1], z=path[j]; float t=(d-lens[j-1])/(lens[j]-lens[j-1]);
            float x=a[0]+(z[0]-a[0])*t, y=a[1]+(z[1]-a[1])*t;
            c.save(); c.translate(x,y); c.rotate((float)Math.toDegrees(Math.atan2(z[1]-a[1],z[0]-a[0])));
            brush.rewind(); brush.moveTo(-4,-4); brush.lineTo(2,0); brush.lineTo(-4,4);
            c.drawPath(brush,stroke(0xd46a4934,4.8f));
            c.drawPath(brush,stroke(chief?0xffff8856:0xffffe5a3,2.2f)); c.restore();
        }
    }

    private void pad(Canvas c,float x,float y,boolean empty,boolean selected,int variant,boolean affordable) {
        if(!empty) {
            // Set stone below every moving unit, aligned with the same world-space footprint as the plot.
            int season=activeChapter==7 || activeChapter==15?2:activeChapter==11 || activeChapter==9 || activeChapter>=20?3:
                    activeChapter==3 || activeChapter==4 || activeChapter==10 || activeChapter==13 || activeChapter==14?1:0;
            c.drawOval(x-32,y-7,x+35,y+12,fill(0x63312b28));
            plinths.stamp(c,season,x,y+10,67,1);
            if(selected)c.drawOval(x-34,y-12,x+34,y+11,stroke(GOLD,2.3f));
            return;
        }
        c.drawOval(x-26,y-9,x+27,y+13,fill(0x6547392d));
        if(ready(SITE+variant)) groundedPiece(c,SITE+variant,x,y+13,57,33);
        else c.drawOval(x-24,y-12,x+24,y+9,fill(0xffa98a60));
        c.drawOval(x-10,y+4,x+10,y+9,fill(0x80442410));
        groundedPiece(c,affordable?SITE_BADGE:SHORTAGE,x,y+8,22,22);
        if(selected) {
            c.drawOval(x-30,y-17,x+30,y+15,stroke(0xff544533,3.8f));
            c.drawOval(x-30,y-17,x+30,y+15,stroke(GOLD,2));
        }
    }

    /** Draw the candidate hero destination in field coordinates while the player holds the field. */
    private final float[] postPreview=new float[2];
    public void heroOrderPreview(Canvas c, Battle b, Battle.Hero player, float worldX, float worldY) {
        if (!Battle.onField(worldX,worldY)) return;
        // The pole must land exactly where the simulation will accept the order at a field edge.
        b.resolvePost(player,worldX,worldY,postPreview);
        float x=postPreview[0], y=postPreview[1];
        float r=Battle.HERO_REACH[player.type];
        c.drawCircle(x,y,r,fill(player==b.ally?0x22ffbf47:0x224ad8b1));
        c.drawCircle(x,y,r,stroke(player==b.ally?0xfffbd368:0xd698fae4,1.75f));
        if(b.mode==Battle.Mode.NIGHT) {
            c.drawCircle(x,y,LIGHT,stroke(0xffffdf77,2.2f));
            for(Battle.Tower f:b.towers)if(f!=null && f.type!=Battle.CAMP && length(f.x-x,f.y-y)<=LIGHT)
                lantern(c,f.x+21,f.y-6,b.time,17);
            for(Battle.Guard g:b.guards)if(length(g.x-x,g.y-y)<=LIGHT)
                diamond(c,g.x-3,g.y-37,4,4,0xffffda62);
        }
        if(player.type==Battle.DRUMMER) {
            c.drawCircle(x,y,Battle.DRUM_RADIUS,stroke(0xdaffcf63,1.6f));
            for(Battle.Tower t:b.towers) if(t!=null && t.type!=Battle.CAMP &&
                    length(t.x-x,t.y-y)<=Battle.DRUM_RADIUS)
                talents.stamp(c,5,t.x+21,t.y-28,19,1f);
        }
        drawOrder(c,player.x,player.y,x,y,true,player==b.ally);
    }

    private void waypoint(Canvas c,Battle.Hero player,boolean ally) {
        drawOrder(c,player.x,player.y,player.targetX,player.targetY,false,ally);
    }

    private void drawOrder(Canvas c,float fromX,float fromY,float x,float y,boolean preview,boolean ally) {
        float dx=x-fromX, dy=y-fromY, distance=length(dx,dy);
        if (!preview && distance<8) return;
        int outline=ally?(preview?0xff4b280f:0xe6583514):(preview?0xff183c38:0xdd234e45);
        int light=ally?(preview?0xffffe19a:0xffffd467):(preview?0xffbbffef:0xff94fada);
        float span=distance-31;
        if (span>0) {
            float ux=dx/distance, uy=dy/distance;
            int count=Math.min(15,1+(int)(span/23));
            brush.reset();
            for (int i=0;i<count;i++) {
                float along=17+(i+.5f)*span/count;
                float cx=fromX+ux*along, cy=fromY+uy*along;
                brush.moveTo(cx-ux*2-uy*2.2f,cy-uy*2+ux*2.2f);
                brush.lineTo(cx+ux*1.8f,cy+uy*1.8f);
                brush.lineTo(cx-ux*2+uy*2.2f,cy-uy*2-ux*2.2f);
            }
            c.drawPath(brush,stroke(outline,preview?4.2f:3.5f));
            c.drawPath(brush,stroke(light,preview?1.8f:1.4f));
        }
        c.save();
        c.translate(x,y);
        float pole=preview?30:19;
        c.scale(x>W-17?-1:1, y<pole+1?-1:1);
        float fly=preview?15:11;
        c.drawLine(0,-1,0,-pole,stroke(outline,3.8f));
        c.drawLine(0,-1,0,-pole,stroke(light,1.5f));
        brush.reset();
        brush.moveTo(0,-pole); brush.lineTo(fly,-pole+1); brush.lineTo(fly-3.8f,-pole+5);
        brush.lineTo(fly-1,-pole+8); brush.lineTo(0,-pole+7); brush.close();
        c.drawPath(brush,fill(ally?GOLD:JADE)); c.drawPath(brush,stroke(outline,1.8f));
        diamond(c,0,0,8.5f,4.4f,outline);
        diamond(c,0,0,5.6f,2.6f,light);
        c.restore();
    }

    private void gate(Canvas c,float x,float y,Battle b) {
        float at=Math.min(x,GATE_CENTER_LIMIT);
        c.drawOval(at-43,y-7,at+43,y+10,fill(0x71323c36));
        int integrity=b.gateDamage();
        if(b.mode==Battle.Mode.SIEGE) groundedPiece(c,CITADEL+integrity,at,y+7,99,88);
        else groundedPiece(c,KEEP+integrity,at,y+7,95,74);
        int warning = integrity==2?0xffff7051:integrity==1?GOLD:0xff77d8a2;
        c.drawRoundRect(at-19,y+7,at+19,y+13,2,2,fill(INK));
        if(b.lives>0)c.drawRoundRect(at-18,y+8,at-18+36*b.lives/(float)b.maxLives,y+12,1,1,fill(warning));
        if(integrity==2) {
            for(int i=0;i<5;i++) {
                float u=(b.time*1.3f+i*.21f)%1;
                float sx=at+18+u*7+3*(float)Math.sin(i*1.9+5*u);
                c.drawCircle(sx,y-28-u*49,1.6f-u,fill(((int)(210*(1-u))<<24)|0xffae4d));
            }
        }
    }

    private final float[] rallyPreview=new float[4];
    private void roadReach(Canvas c,Battle.Stage stage,float x,float y,float radius,boolean extension) {
        // Use the simulation's rounded road centreline. The outer band is the next level only.
        brush.rewind(); brush.addCircle(x,y,radius,Path.Direction.CW);
        int mark=c.save(); c.clipPath(brush);
        brush.rewind();
        for(Battle.Road lane:stage.roads) {
            brush.moveTo(lane.path[0][0],lane.path[0][1]);
            for(int i=1;i<lane.path.length;i++)brush.lineTo(lane.path[i][0],lane.path[i][1]);
        }
        c.drawPath(brush,stroke(extension?0xd46d4524:0xd91c5048,10));
        c.drawPath(brush,stroke(extension?0xffffc557:0xf075edc3,5.5f));
        c.restoreToCount(mark);
    }
    void campFlag(Canvas c,float x,float y,boolean allowed) {
        int ink=allowed?JADE:0xffff996c;
        c.drawOval(x-14,y-6,x+14,y+6,fill(0xaf153535));
        c.drawOval(x-14,y-6,x+14,y+6,stroke(ink,2));
        c.drawLine(x,y,x,y-31,stroke(INK,3.6f));
        c.drawLine(x,y,x,y-31,stroke(GOLD,1.7f));
        tri(c,x-1,y-31,x+23,y-24,x-1,y-15,INK);
        tri(c,x+1,y-28,x+17,y-24,x+1,y-18,ink);
        if(!allowed) {
            c.drawLine(x-6,y-3,x+6,y+3,stroke(ink,2.4f));
            c.drawLine(x-6,y+3,x+6,y-3,stroke(ink,2.4f));
        }
    }
    private void briarPatches(Canvas c,Battle b) {
        for(int i=0;i<b.patches.size();i++) {
            Battle.Briars vines=b.patches.get(i);
            float r=vines.radius,x=vines.x,y=vines.y;
            float fade=Math.min(1,vines.life*4);
            c.drawCircle(x,y,r,fill(((int)(44*fade)<<24)|0x76bc23));
            c.drawCircle(x,y,r,stroke(((int)(210*fade)<<24)|0x486524,1.55f));
            signs().stamp(c,13,x,y+r*.52f,1.74f*r,.82f*fade);
        }
    }
    private void tower(Canvas c,Battle.Tower t,boolean selected) {
        float size=64+(t.level-1)*5;
        c.drawOval(t.x-25,t.y-7,t.x+26,t.y+6,fill(0x882a2425));
        int piece=t.alternate?alternatePiece(t.type):towerPiece(t.type,t.level);
        boolean mirror=t.type==0 && t.aimX<t.x || t.type==1 && t.aimX>t.x && t.aimY!=t.y;
        if(mirror){c.save(); c.scale(-1,1,t.x,t.y);}
        groundedPiece(c,ready(piece)?piece:towerPiece(t.type,1),t.x,t.y+2,size+7,size);
        if(mirror)c.restore();
        float plate=t.level*3.6f+3;
        c.drawRoundRect(t.x-plate-.8f,t.y+1.6f,t.x+plate+.8f,t.y+11,3,3,fill(0xff32281e));
        c.drawRoundRect(t.x-plate,t.y+2,t.x+plate,t.y+10,3,3,fill(selected?0xff695a38:0xff354c45));
        for(int i=0;i<t.level;i++) diamond(c,t.x+(i-(t.level-1)*.5f)*6.6f,t.y+6,2.3f,2.3f,GOLD);
        if(t.stunned>0 || t.dim) {
            float x=t.x+17,y=t.y-46;
            c.drawCircle(x,y,10,fill(0xf43b182e));
            c.drawCircle(x,y,10,stroke(0xffffc879,1.4f));
            if(t.stunned>0) {
                c.drawLine(x-3,y-4,x-3,y+4,stroke(0xffffcf5e,3));
                c.drawLine(x+3,y-4,x+3,y+4,stroke(0xffffcf5e,3));
            } else for(int i=-3;i<=3;i+=6) {
                c.drawLine(x-4,y+i-1,x,y+i+2,stroke(0xffff9181,2.5f));
                c.drawLine(x+4,y+i-1,x,y+i+2,stroke(0xffff9181,2.5f));
            }
        }
        if(t.flash<=0)return;
        float rise=1-t.flash;
        if(t.type>=Battle.EMBER) {
            float w=16+rise*14;
            signs().stamp(c,t.type-Battle.EMBER+5,t.x,t.y-40+w*.42f,w,.82f*t.flash);
        } else if(t.type==Battle.THUNDER) {
            float y=t.y-(t.alternate?44:46+2*t.level);
            c.save(); c.translate(t.x,y); c.rotate(72*rise);
            float width=36+18*rise;
            volleys.stamp(c,t.alternate?11:10,0,width*.43f,width,t.flash);
            c.restore();
        } else if(t.type==Battle.CAMP) {
            volleys.stamp(c,9,t.x,t.y-3-rise*8,29+12*rise,t.flash);
        } else {
            float dx=t.aimX-t.x,dy=t.aimY-13-(t.y-31);
            c.save(); c.translate(t.x,t.y-31); c.rotate((float)Math.toDegrees(Math.atan2(dy,dx)));
            if(t.type==0) {
                volleys.stamp(c,t.alternate?3:0,13+10*rise,6,13+7*rise,t.flash);
            } else if(t.type==1) {
                c.rotate(-32);
                volleys.stamp(c,7,12+7*rise,8,21+9*rise,t.flash);
            } else {
                c.translate(10,0); c.rotate(140*rise);
                float width=23+14*rise;
                volleys.stamp(c,8,0,width*.43f,width,t.flash);
            }
            c.restore();
        }
    }

    private float gait(Battle.Enemy e,int stage) {
        float cycle=e.progress/(e.kind==1?43f:e.kind==2?23f:25f)+.31f*e.id;
        if(e.kind==Battle.BEAST && stage==1)cycle=e.age*2.9f;
        if(e.kind==3)cycle=stage==2 && !innerKeep?e.age:
                stage==1 || stage==3 && innerKeep?e.progress/46f:e.progress/29f;
        return cycle;
    }
    private void falling(Canvas c,Battle.Effect fx,int stage) {
        Battle.Enemy e=fx.fallen;
        float p=Math.max(0,fx.fallProgress()),fade=1-p*p;
        float kick=(float)Math.sin(p*Math.PI);
        int pose=((int)(4*gait(e,stage)))&3;
        c.save(); c.translate(fx.x-e.facing*6*p,fx.y-3*kick+5*p*p);
        c.scale(e.facing,1); c.rotate(-p*(e.kind==3?8:19));
        imagePaint.setAlpha((int)(255*fade));
        if(p>0 && p<.52f)imagePaint.setColorFilter(impactInk);
        enemyPose(c,e.kind,stage,pose);
        imagePaint.setAlpha(255); imagePaint.setColorFilter(null); c.restore();
    }
    private void enemy(Canvas c,Battle.Enemy e,Battle b) {
        int stage=b.stageIndex;
        boolean boss=e.kind==3;
        float width=boss?61:e.kind==1?46:40;
        float cycle=gait(e,stage);
        int pose=((int)(4*cycle))&3;
        float stride=(float)Math.cos(6.2831853f*cycle);
        float lift=boss?Math.abs(stride)*(stage==3 && !innerKeep?.4f:1.3f):stride*stride*(e.kind==1?1.3f:.95f);
        if(b.flying(e))lift+=12+stride*3;
        float x=e.x,y=e.y;
        if(b.charging(e) || e.hastened) {
            float phase=e.progress/19f%1;
            for(int i=0;i<(boss?3:2);i++) {
                float back=x-e.facing*((boss?24:13)+phase*10+(i%2)*3);
                float z=y-5-i*(boss?8:5);
                float lead=back+e.facing*(boss?22:12);
                c.drawLine(back,z,lead,z,stroke(0xb9903020,2.9f));
                c.drawLine(back,z,lead,z,stroke(0xfaffcb7a,1.35f));
            }
        }
        c.drawOval(x-width*.27f,y-3.2f,x+width*.29f,y+3.4f,fill(0x753d3e32));
        c.drawArc(x-width*.25f,y-3.6f,x+width*.25f,y+4.1f,24,132,false,stroke(0xd67d4c2f,1.65f));
        if(e.slow>0) {
            c.drawOval(x-width*.32f,y-4,x+width*.32f,y+4,stroke(0xde74caba,1.6f));
            c.drawLine(x-5,y+3,x-1,y-3,stroke(0xc8d9edcd,1.6f));
        }
        // Source sprites all face right. Mirror only when the route turns back toward the left.
        c.save();c.translate(x-e.facing*e.hit*(boss?1:2.4f),y-lift);c.scale(e.facing,1);
        c.rotate(stride*(boss?.9f:.55f)-e.hit*(boss?2:5));
        enemyPose(c,e.kind,stage,pose);
        if(e.hit>.4f) {
            imagePaint.setColorFilter(impactInk); imagePaint.setAlpha((int)(e.hit*228));
            enemyPose(c,e.kind,stage,pose);
            imagePaint.setColorFilter(null); imagePaint.setAlpha(255);
        }
        c.restore();
        if(e.burns>0)signs().stamp(c,10,x-width*.34f,y-2,13+3*e.burnTime,.96f);
        if(e.rooted>0)signs().stamp(c,8,x,y+6,38,Math.min(1,e.rooted*6));
        if(e.sheltered) {
            c.drawArc(x-12,y-6,x+12,y+3,14,152,false,stroke(0xff6d3416,3.3f));
            c.drawArc(x-12,y-6,x+12,y+3,14,152,false,stroke(0xffffd56c,1.6f));
        }
        if(e.bound>0) {
            float r=width*.38f, remaining=e.bound/e.bindingTime();
            c.drawOval(x-r,y-5,x+r,y+4,stroke(0xff482061,3.1f));
            c.drawArc(x-r,y-5,x+r,y+4,-90,360*remaining,false,stroke(0xffebb6ff,1.9f));
            for(int side=-1;side<=1;side+=2) {
                diamond(c,x+side*r,y-3,3.9f,8*remaining+3,0xff772d9e);
                diamond(c,x+side*r,y-4,2.5f,5*remaining+2,0xfff0ccff);
            }
        }
        if(e.shieldFlash>0) {
            float u=1-e.shieldFlash/.24f,at=x+17*e.facing;
            int fade=(int)((1-u)*255)<<24;
            c.drawCircle(at,y-19,8+u*12,stroke(fade|0x94fff9,2.5f));
            fx.stamp(c,GLINT,at,y-7,20+u*14,1-u);
        }
    }
    private float enemyHeight(Battle.Enemy e,int stage) {
        if(e.kind==3)return innerKeep?lords().heights[stage]:55;
        if(e.kind==Battle.ADEPT)return adepts.heights[stage];
        if(e.kind==Battle.BEAST)return beasts.heights[stage]+(stage==1?14:0);
        if(e.kind==Battle.VANGUARD)return vanguard.heights[stage];
        return e.kind==2?40:e.kind==1?38:34;
    }
    private void focusMark(Canvas c,Battle b,Battle.Enemy e) {
        float x=e.x,y=e.y,r=e.kind==3?25:17;
        float pulse=(float)Math.sin(b.time*7);
        dst.set(x-r,y-7,x+r,y+6);
        for(int pass=0;pass<3;pass++) {
            Paint p=pass==0?stroke(0xff622015,5):pass==1?stroke(0xffffd466,3.2f):stroke(0xffff4a1e,1.8f);
            c.drawArc(dst,-64,128,false,p);
            c.drawArc(dst,116,128,false,p);
        }
        // Reserve the marked soldier before fitting neighbouring health bars. Keep a
        // chief's shield pips and a specialist's wards distinct from the red pennant.
        enemyStatus(c,e,b.stageIndex);
        float top=y-enemyHeight(e,b.stageIndex)-9;
        if(e.kind==3 || e.wards>0)top-=10;
        float side=Math.max(17,Math.min(25,23/fieldPixelScale+9));
        float tip=separateBar(x,top,side*.45f,false);
        for(int i=1;i<=3;i++)separateBar(x,tip-i*6,side*.45f,false);
        groundedPiece(c,FOCUS,x,tip-1+pulse,side,side);
    }
    private void enemyStatus(Canvas c,Battle.Enemy e,int stage) {
        boolean boss=e.kind==3;
        float x=e.x,y=e.y,height=enemyHeight(e,stage);
        if(e.muted>0 && (boss || e.kind>=Battle.VANGUARD))
            petals.stamp(c,6,x+(boss?23:17),y-height+11,boss?23:20,Math.min(1,e.muted*5));
        if(e.wards>0 && !boss) {
            float top=separateBar(x,y-height-4,e.wards*5f,false);
            for(int j=0;j<e.wards;j++) {
                float at=x+10*j-5*(e.wards-1);
                diamond(c,at,top,5,4.5f,0xff173e41);
                diamond(c,at,top,3,2.7f,0xff75f7ed);
            }
        }
        if(e.hp<e.maxHp || boss || e.marked>0) {
            float w=boss?34:20, top=separateBar(x,y-height-3,w*.5f,boss);
            if(e.marked>0) {
                float left=x-w/2-6;
                diamond(c,left,top,5,5,0xff582049);
                diamond(c,left,top,3.3f,3.3f,0xffff7dbc);
                c.drawLine(x-w/2,top+4,x-w/2+w*e.marked/e.markLife,top+4,stroke(0xffff6ea8,1.55f));
            }
            if(boss) {
                if(e.wards>0) {
                    for(int j=0;j<e.wards;j++) {
                        float at=x+9*j-4.5f*(e.wards-1);
                        diamond(c,at,top-8,5,4.5f,0xff774225);
                        diamond(c,at,top-8,3.3f,2.7f,0xffffe766);
                    }
                } else {
                    diamond(c,x,top-8,5,4,0xff4e3a31); diamond(c,x,top-8,3.1f,2.3f,GOLD);
                }
            }
            c.drawRoundRect(x-w/2-1,top-2.2f,x+w/2+1,top+2.2f,1.7f,1.7f,fill(0xff443a32));
            c.drawRoundRect(x-w/2,top-1.2f,x-w/2+w*Math.max(0,e.hp/e.maxHp),top+1.2f,1,1,fill(boss?GOLD:0xffff986a));
        }
    }

    // Pack nearby bars into short rows. Keep each attached to its unit as files pass one another.
    private float separateBar(float x,float y,float radius,boolean chief) {
        float top=y;
        for(int row=0;row<3;row++) {
            float next=top;
            for(int i=0;i<bars;i++)if(Math.abs(barX[i]-x)<radius+barRadius[i]+2 &&
                    Math.abs(barY[i]-top)<5.5f)
                next=Math.min(next,barY[i]-6);
            if(next==top || next<y-18)break;
            top=next;
        }
        if(bars<barX.length) {
            barX[bars]=x; barY[bars]=top; barRadius[bars++]=radius;
            if(chief && bars<barX.length) {
                barX[bars]=x;barY[bars]=top-8;barRadius[bars++]=5;
            }
        }
        return top;
    }

    private void enemyPose(Canvas c,int kind,int stage,int pose) {
        if(kind==Battle.ADEPT)adepts.draw(c,stage,pose,imagePaint,fieldPixelScale,true);
        else if(kind==Battle.BEAST)beasts.draw(c,stage,pose,imagePaint,fieldPixelScale,true);
        else if(kind==Battle.VANGUARD)vanguard.draw(c,stage,pose,imagePaint,fieldPixelScale,true);
        else if(kind!=3) march.draw(c,kind,pose,imagePaint,fieldPixelScale,true);
        else if(innerKeep) lords().draw(c,stage,pose,imagePaint,fieldPixelScale,true);
        else if(stage<3) captains.draw(c,stage,pose,imagePaint,fieldPixelScale,true);
        else escort.draw(c,0,pose,imagePaint,fieldPixelScale,true);
    }
    private void hero(Canvas c,Battle b,Battle.Hero player) {
        float x=player.x,y=player.y;
        float dx=player.targetX-x, dy=player.targetY-y;
        boolean moving=dx*dx+dy*dy>9, attacking=player.flash>0;
        boolean mounted=player.type==1;
        boolean veteran=player.type>=Battle.FALCON;
        float radius=mounted?20:17, height=mounted?52:48, width=mounted?59:50;
        c.drawOval(x-radius-1,y-6,x+radius+1,y+6,fill(0x71274742));
        c.drawOval(x-radius,y-5,x+radius,y+6,stroke(0xff285a50,3.2f));
        c.drawOval(x-radius,y-5,x+radius,y+6,stroke(b.ally==player?GOLD:JADE,1.7f));
        int facing=player.facing;
        if (attacking) {
            // Movement updates facing on its next tick, even while a shot at the other side is still visible.
            int effectType=mounted?6:player.type==Battle.DRUMMER?14:player.type==Battle.FROST?16:
                    player.type==Battle.FALCON?Battle.Effect.FALCON:player.type==Battle.WARDEN?Battle.Effect.BASH:
                    player.type==Battle.LOTUS?Battle.Effect.DEW:player.type==Battle.LANTERN?Battle.Effect.WISP:3;
            for (int i=b.effects.size()-1;i>=0;i--) {
                Battle.Effect hit=b.effects.get(i);
                if (hit.type==effectType || (player.type==Battle.DRUMMER && hit.type==15)) {
                    facing=hit.toX>=hit.x?1:-1;
                    break;
                }
            }
        }
        c.save();c.translate(x,y);c.scale(facing,1);
        if(veteran) {
            int row=player.type%2;
            Motion poses=player.type>=Battle.LOTUS?wardens:reinforcements;
            if(attacking || !moving) {
                int pose=attacking?(player.flash>.91f?0:player.flash>.68f?1:player.flash>.24f?2:3):0;
                poses.draw(c,row+2,pose,imagePaint,fieldPixelScale,false);
            } else {
                float cycle=player.distance/62;
                c.translate(0,-1.35f*Math.abs((float)Math.sin(2*Math.PI*cycle)));
                poses.draw(c,row,((int)(cycle*4))&3,imagePaint,fieldPixelScale,true);
            }
        } else if(attacking) {
            int pose=player.flash>.84f?0:player.flash>.49f?1:player.flash>.22f?2:3;
            action.draw(c,player.type,pose,imagePaint,fieldPixelScale,false);
        } else if(moving) {
            float cycle=player.distance/(mounted?81:65);
            c.translate(0,-1.35f*Math.abs((float)Math.sin(2*Math.PI*cycle)));
            run.draw(c,player.type,((int)(cycle*4))&3,imagePaint,fieldPixelScale,true);
        } else groundedPiece(c,heroPiece(player.type),0,1,width,height);
        c.restore();
    }

    private void guard(Canvas c,Battle.Guard g) {
        boolean march=g.marching();
        float cycle=g.age*3.55f;
        float bob=march?(float)Math.abs(Math.sin(cycle*2*Math.PI))*.9f:0;
        c.drawOval(g.x-9,g.y-2,g.x+10,g.y+3,fill(0x78374937));
        boolean braced=g.home!=null && g.home.alternate;
        c.drawArc(g.x-10,g.y-3,g.x+10,g.y+4,18,149,false,stroke(braced?0xff8eceff:JADE,braced?2.4f:1.4f));
        c.save(); c.translate(g.x,g.y-bob); c.scale(g.facing,1);
        if(march)escort.draw(c,1,((int)(4*cycle))&3,imagePaint,fieldPixelScale,false);
        else if(g.flash>0 || g.opponent!=0) {
            int pose=g.flash>.8f?0:g.flash>.54f?1:g.flash>.2f?2:3;
            if(pose==1 || pose==2)c.translate(3,0);
            escort.draw(c,2,pose,imagePaint,fieldPixelScale,false);
        } else groundedPiece(c,GUARD,0,1,35,34);
        if(braced) {
            c.drawArc(1,-25,17,-2,-73,146,false,stroke(0xdf174466,3.8f));
            c.drawArc(1,-25,17,-2,-73,146,false,stroke(0xff94f7ff,1.9f));
        }
        c.restore();
        if(g.life<g.maxLife()) {
            c.drawRect(g.x-7,g.y+4,g.x+7,g.y+6,fill(INK));
            c.drawRect(g.x-7,g.y+4,g.x-7+14*g.life/g.maxLife(),g.y+5.5f,fill(JADE));
        }
    }

    private void shaft(Canvas c,float dx,float dy,float x,float y,boolean focus) {
        c.save();
        c.translate(x,y);
        c.rotate((float)Math.toDegrees(Math.atan2(dy,dx)));
        float width=focus?31:24;
        volleys.stamp(c,focus?2:1,-width*.45f,width*.175f,width,1);
        c.restore();
    }
    private void tumblingStone(Canvas c,float x,float y,float dx,float dy,float flight,int kind) {
        float lift=kind==6?34:38;
        float cx=x+dx*flight,cy=y+dy*flight-4*lift*flight*(1-flight);
        float r=kind==4?6:8;
        arcTrail(c,x,y,dx,dy,flight,lift,kind==6?0x92ffff:kind==5?0xff9743:0xffdb89);
        c.save();
        c.translate(cx,cy);
        c.rotate(176*flight*(dx>=0?1:-1));
        volleys.stamp(c,kind,0,r,r*2,1);
        c.restore();
    }
    private void arcTrail(Canvas c,float x,float y,float dx,float dy,float flight,float lift,int tint) {
        for(int i=1;i<=3;i++) {
            float a=flight-i*.075f;
            if(a>0)c.drawCircle(x+dx*a,y+dy*a-4*lift*a*(1-a),4.2f-i,
                    fill(((210-i*41)<<24)|tint));
        }
    }
    private void drawArc(Canvas c,Battle.Effect e,float tx,float ty) {
        // The shape holds for each discharge. Advance the bright tip without flickering the whole bolt.
        float elapsed=e.maxLife-e.life;
        float head=1+(elapsed-e.flightTime())/.063f;
        if(head<=0)return;
        float tail=Math.max(0,(elapsed-e.flightTime())/(e.maxLife-e.flightTime()));
        boolean focus=e.type==Battle.Effect.THUNDERBOLT;
        int alpha=(int)(255*(1-tail*tail));
        int accent=focus?0xffb329:0xc061ff,shade=focus?0x9c3207:0x4c178b;
        float sx=e.x,sy=e.y,dx=tx-sx,dy=ty-sy,d=Math.max(1,length(dx,dy));
        float nx=-dy/d,ny=dx/d;
        float spread=Math.min(6,d*.075f),weight=focus?1.3f:1;
        int steps=Math.max(4,Math.round(d/11));
        brush.rewind(); brush.moveTo(sx,sy);
        float tipX=sx,tipY=sy;
        for(int i=1;i<=steps;i++) {
            float f=Math.min(head,i/(float)steps);
            float kink=(i%2==0?-1:1)*spread*(i%3==0?.43f:1)*Math.min(1,(1-f)*steps);
            tipX=sx+dx*f+nx*kink;
            tipY=sy+dy*f+ny*kink;
            brush.lineTo(tipX,tipY);
            if(f>=head)break;
        }
        c.drawPath(brush,stroke((alpha*2/3<<24)|shade,6.4f*weight));
        c.drawPath(brush,stroke((alpha<<24)|accent,3.8f*weight));
        c.drawPath(brush,stroke((alpha<<24)|0xfffce8,1.65f*weight));
        if(head<1) {
            c.drawCircle(tipX,tipY,3.6f,fill(0xfffffbd6));
        } else {
            float flash=(1-tail)*weight;
            c.drawCircle(tx,ty,10*flash,fill((alpha/2<<24)|accent));
            diamond(c,tx,ty,4*flash,12*flash,(alpha<<24)|0xfffee2);
            diamond(c,tx,ty,10*flash,3*flash,(alpha<<24)|0xfffee2);
            if(focus) c.drawOval(tx-24*tail,e.toY-9*tail,tx+24*tail,e.toY+9*tail,
                    stroke((alpha<<24)|0xffcc52,2.8f*(1-tail)));
        }
    }
    static int signalColor(Battle.Signal which) {
        switch(which) {
            case BIRD:return 0xffff974c;
            case TIGER:return 0xff93deff;
            case DRAGON:return 0xff76ffe6;
            case TORTOISE:return 0xffcf9bff;
            default:return 0xffffdf8e;
        }
    }
    private void summon(Canvas c,Battle.Effect e,float t) {
        Battle.Signal which=e.spirit;
        int hue=signalColor(which)&0xffffff;
        float x=e.x, y=e.y, lift=1-t,fade=1-t*t;
        float spread=Math.min(1,t*2.8f), r=which.radius*spread*(2-spread);
        int bright=((int)(fade*243)<<24)|hue;
        c.drawCircle(x,y,r,fill(((int)(34*fade)<<24)|hue));
        c.drawCircle(x,y,r,stroke(bright,1.6f+1.5f*lift));
        // The summoning seal expands to the actual reticle. Keep the impact centre visible.
        int spokes=which==Battle.Signal.TORTOISE?6:8;
        for(int i=0;i<spokes;i++) {
            float angle=6.283185f*i/spokes+t*.56f;
            float px=x+r*(float)Math.cos(angle), py=y+r*(float)Math.sin(angle);
            diamond(c,px,py,3*fade,6*fade,bright);
            if(which==Battle.Signal.TORTOISE)
                diamond(c,px,py-8*fade,2*fade,9*fade,0x00fff1ff|((int)(fade*255)<<24));
        }
        float rise=Math.min(1,t*4), size=Math.min(which==Battle.Signal.BIRD?134:114,summonBounds.height()*.46f);
        float height=size;
        if(summons!=null) {
            Rect frame=summons.frames[which.guardian()];
            height=size*frame.height()/frame.width();
        }
        // Fit the creature between controls even when aiming along a panned, zoomed edge.
        // The summoned ring always stays on the player's target.
        if(x+which.radius<summonBounds.left || x-which.radius>summonBounds.right ||
                y+which.radius<summonBounds.top || y-which.radius>summonBounds.bottom)return;
        float above=y-summonBounds.top;
        float foot=above>=height+10 || above>=summonBounds.bottom-y ?
                y-12-16*rise-15*t*t:y+height+40-17*rise;
        foot=Math.max(summonBounds.top+height,Math.min(summonBounds.bottom,foot));
        float cx=Math.min(summonBounds.right-size*.51f,Math.max(summonBounds.left+size*.51f,x));
        float alpha=Math.min(1,rise*2)*Math.min(1,lift*2.4f);
        if(summons!=null)summons.stamp(c,which.guardian(),cx,foot,size,alpha);
        if(which==Battle.Signal.TIGER) {
            for(int i=-1;i<=1;i++) {
                float sx=x+22+i*13,sy=y-43+i*6;
                c.drawLine(sx,sy,sx-52*spread,sy+68*spread,stroke(bright,4.8f*fade));
                c.drawLine(sx,sy,sx-52*spread,sy+68*spread,stroke(((int)(fade*255)<<24)|0xedffff,2*fade));
            }
        } else if(which==Battle.Signal.DRAGON) {
            for(int i=0;i<3;i++) {
                float rr=14+r*(.5f+i*.13f);
                c.drawArc(x-rr,y-rr,x+rr,y+rr,120*i-200*t,102,false,stroke(bright,5*fade));
            }
        } else if(which==Battle.Signal.BIRD)
            fx.stamp(c,FIRE,x,y+20,65+22*t,fade);
    }
    private void ritualShot(Canvas c,Battle.Effect e,float t) {
        int i=e.type-Battle.Effect.FIREBIRD;
        if(e.type>=Battle.Effect.SCORCH) {
            signs().stamp(c,e.type==Battle.Effect.THORN?8:5,e.x,e.y+3-15*t,15+14*t,1-t);
            return;
        }
        float contact=e.flightTime()/e.maxLife;
        float x=e.x,y=e.y,dx=e.toX-x,dy=e.toY-y-14;
        if(t<contact) {
            float u=t/contact;
            float arch=i==0?13:i==4?0:6;
            float ax=x+dx*u,ay=y+dy*u-4*u*(1-u)*arch;
            c.save(); c.translate(ax,ay);
            c.rotate((float)Math.toDegrees(Math.atan2(dy-4*arch*(1-2*u),dx)));
            float w=e.enhanced?38:29;
            signs().stamp(c,i,-w*.28f,w*.30f,w,1);
            c.restore();
            return;
        }
        float u=(t-contact)/(1-contact),pop=(2-u)*u,fade=1-u;
        if(i==4 && e.enhanced) {
            float r=68*pop;
            c.drawCircle(e.toX,e.toY,r,stroke(((int)(208*fade)<<24)|0xffb944,2.3f));
        }
        int motif=e.enhanced && i==2?12:e.enhanced && i==1?11:5+i;
        float width=(e.enhanced?25:19)+20*pop;
        signs().stamp(c,motif,e.toX,e.toY+2-11*pop,width,1-u*u);
    }
    private void wardenSpell(Canvas c,Battle.Effect e,float t) {
        if(e.type==Battle.Effect.MEND) {
            petals.stamp(c,2,e.toX,e.toY-16-28*t,20+9*(1-t),1-t*t);
            return;
        }
        boolean dew=e.type==Battle.Effect.DEW || e.type==Battle.Effect.BLOOM;
        boolean burst=e.type==Battle.Effect.BLOOM || e.type==Battle.Effect.HUSH;
        float contact=.142f/e.maxLife,x=e.x,y=e.y-30,tx=e.toX,ty=e.toY-13;
        if(t<contact) {
            if(burst)return;
            float u=t/contact;
            c.save(); c.translate(x+(tx-x)*u,y+(ty-y)*u-22*u*(1-u));
            c.rotate((float)Math.toDegrees(Math.atan2(ty-y-22*(1-2*u),tx-x)));
            petals.stamp(c,dew?0:4,-3,10,30,1); c.restore();
            return;
        }
        float u=(t-contact)/(1-contact),pop=u*(2-u),fade=1-u*u;
        if(!burst) {
            petals.stamp(c,dew?3:7,tx,ty+9-12*pop,19+13*pop,fade);
            return;
        }
        float r=(dew?Battle.BLOSSOM_RADIUS:Battle.SILENCE_RADIUS)*pop;
        c.drawOval(tx-r,e.toY-r*.65f,tx+r,e.toY+r*.65f,stroke(((int)(206*(1-u))<<24)|(dew?0x71ffcc:0x7dedff),2));
        petals.stamp(c,dew?1:5,tx,ty+12-13*u,31+22*pop,fade);
        for(int i=0;i<5;i++) {
            double angle=i*1.25664+u;
            petals.stamp(c,dew?3:7,tx+r*(float)Math.cos(angle),ty+4+r*.55f*(float)Math.sin(angle),14,fade);
        }
    }
    private void effect(Canvas c,Battle.Effect e) {
        float t=Math.max(0,Math.min(1,1-e.life/e.maxLife));
        if(e.type==Battle.Effect.BELL || e.type==Battle.Effect.SKIP || e.type==Battle.Effect.WARD) {
            float u=t*(2-t),px=e.x+(e.toX-e.x)*u;
            float py=e.y-17+(e.toY-e.y-(e.type==Battle.Effect.BELL?22:0))*u;
            int colour=((int)(236*(1-t*t))<<24)|(e.type==Battle.Effect.BELL?0xffcc48:
                    e.type==Battle.Effect.SKIP?0xcd94ff:0x8bffff);
            float r=5+u*16;
            c.drawCircle(px,py,r,stroke(colour,2.7f));
            if(e.type==Battle.Effect.WARD)diamond(c,px,py,7,8,colour);
            else c.drawCircle(px,py,r*.62f,stroke(colour,1.6f));
            return;
        }
        if(e.type>=Battle.Effect.DEW && e.type<=Battle.Effect.HUSH) {
            wardenSpell(c,e,t);
            return;
        }
        if(e.type>=Battle.Effect.FIREBIRD && e.type<=Battle.Effect.THORN) {
            ritualShot(c,e,t);
            return;
        }
        float x=e.x,y=e.y-19,tx=e.toX,ty=e.toY-13;
        if(e.soundType()<=2)y=e.y-31;
        if (e.type==6) {
            x+=e.toX>=e.x?16:-16;
            y=e.y-32;
        }
        float dx=tx-x,dy=ty-y,d=Math.max(1,length(dx,dy));
        float contact=e.flightTime()/e.maxLife;
        float flight=Math.min(1,t/contact);
        float xx=x+dx*flight, yy=y+dy*flight;
        float impactPhase=Math.max(0,(t-contact)/(1-contact));
        float pop=1-(1-impactPhase)*(1-impactPhase);
        switch(e.type) {
            case Battle.Effect.SUMMON: summon(c,e,t);break;
            case Battle.Effect.SPILL:
                journey.stamp(c,10,x+28*t,y-22*(float)Math.sin(t*Math.PI),20,1-t*t);
                break;
            case Battle.Effect.STORES:
                journey.stamp(c,10,x,y-43*t,29,1-t*t);
                talents.stamp(c,5,x+24,y-43*t,17,1-t*t);
                break;
            case Battle.Effect.SPARK:
            case Battle.Effect.LINK:
            case Battle.Effect.THUNDERBOLT:
                drawArc(c,e,tx,ty);
                break;
            case Battle.Effect.FALCON: {
                float elapsed=e.maxLife-e.life;
                if(elapsed<.076f)break;
                if(impactPhase>0) {
                    fx.stamp(c,GLINT,tx,ty+11,20+14*pop,1-impactPhase);
                    break;
                }
                float u=Math.max(0,(elapsed-.076f)/(e.flightTime()-.076f));
                float arc=(float)Math.sin(Math.PI*u)*Math.min(41,d*.33f);
                int facing=tx>=x?1:-1;
                float cx=x+15*facing+(dx-15*facing)*u;
                float cy=y-16+(dy+16)*u-arc;
                int wing=u<.32f?0:u<.56f?1:2;
                c.save(); c.translate(cx,cy); c.scale(facing,1);
                c.rotate(wing<2?-12:17);
                c.drawLine(-36,0,-8,0,stroke(0xb8ffb3e0,2.2f));
                hawk.stamp(c,wing,0,wing==0?12:wing==1?10:6,wing==2?33:29,1);
                c.restore();
                break;
            }
            case Battle.Effect.BRAND:
                if(impactPhase>0)hawk.stamp(c,3,tx,ty+19,30+21*pop,1-impactPhase*impactPhase);
                break;
            case Battle.Effect.BASH:
                if(impactPhase>0) {
                    c.save(); c.translate(tx,ty); c.scale(dx>=0?-1:1,1);
                    hawk.stamp(c,4,0,18,26+15*pop,1-impactPhase*impactPhase); c.restore();
                }
                break;
            case Battle.Effect.PULSE: {
                float u=Math.max(0,(t-.11f)/.89f);
                float radius=Battle.PUSH_RADIUS*(.33f+.67f*(2-u)*u);
                hawk.stamp(c,5,x,e.y+radius*.52f,radius*2,.89f*(1-u*u));
                break;
            }
            case Battle.Effect.AID:
                localAid.stamp(c,0,x,e.y+6-12*t,27+13*pop,.82f*(1-t*t));
                break;
            case Battle.Effect.AID+1:
                localAid.stamp(c,1,x+40-69*t,e.y+12-7*t,51+11*t,.8f*(1-t*t));
                break;
            case Battle.Effect.AID+2:
                localAid.stamp(c,2,x+18-102*t,e.y+9,49+18*t,.88f*(1-t*t*t));
                break;
            case Battle.Effect.AID+3:
                if(impactPhase<=0) {
                    float r=1-flight;
                    localAid.stamp(c,3,tx+21+116*r,ty+14-127*r,46+17*flight,1);
                } else {
                    fx.stamp(c,FIRE,tx,e.toY+6,46+30*pop,1-impactPhase*impactPhase);
                    fx.stamp(c,GLINT,tx,ty+15,32+17*pop,1-impactPhase);
                }
                break;
            case Battle.Effect.ALTERNATE:
                if(impactPhase==0)shaft(c,dx,dy,xx,yy,true);
                else volleys.stamp(c,3,tx,ty+13,21+22*pop,1-impactPhase);
                break;
            case Battle.Effect.ALTERNATE+1:
                if(impactPhase==0) {
                    tumblingStone(c,x,y,dx,dy,flight,6);
                } else {
                    fx.stamp(c,ROCKS,tx,ty+16,34+21*pop,1-impactPhase*impactPhase);
                    talents.stamp(c,3,tx,ty+17,18+28*pop,1-impactPhase);
                }
                break;
            case Battle.Effect.ALTERNATE+2:
                c.drawLine(x,y,xx,yy,stroke(0xb9175369,3.8f));
                c.drawLine(x,y,xx,yy,stroke(0xe496f6ff,1.5f));
                if(impactPhase>0)talents.stamp(c,3,tx,ty+14,27+20*pop,1-impactPhase*impactPhase);
                break;
            case 0:
                if(impactPhase>0) { fx.stamp(c,GLINT,tx,ty+9,14+14*pop,1-impactPhase); break; }
                shaft(c,dx,dy,xx,yy,false); break;
            case 1:
                if(impactPhase>0) {
                    float r=8+28*pop;
                    c.drawOval(tx-r,ty+12-r*.38f,tx+r,ty+12+r*.38f,
                            stroke(((int)(210*(1-impactPhase))<<24)|0xffd57b,2));
                    fx.stamp(c,ROCKS,tx,ty+16,29+27*pop,1-impactPhase*impactPhase);
                    break;
                }
                tumblingStone(c,x,y,dx,dy,flight,e.enhanced?5:4);
                break;
            case 2:
                if(impactPhase>0) {
                    fx.stamp(c,RALLY,tx,ty+16,17+13*pop,.78f*(1-impactPhase));
                    break;
                }
                int links=Math.max(1,Math.round(d*flight/6));
                for(int i=1;i<=links;i++) {
                    float ratio=i*flight/links;
                    float cx=x+dx*ratio,cy=y+dy*ratio+6*(float)Math.sin(ratio*Math.PI);
                    c.drawCircle(cx,cy,2.5f,stroke(0xff19453e,2.1f));
                    c.drawCircle(cx,cy,2.4f,stroke(i%2==0?0xff91c5a2:0xffc9fcda,1.2f));
                } break;
            case 3:
                c.save(); c.translate(tx,ty-4); c.scale(dx<0?-1:1,1); c.rotate(33-59*t);
                fx.stamp(c,CUT,0,17,35+20*t,1-t*t); c.restore();
                break;
            case 4: {
                float radius=8+(Battle.SKILL_RADIUS-8)*(2-t)*t, alpha=1-t;
                c.drawCircle(e.toX,e.toY,radius,fill(((int)(40*alpha)<<24)|0xfee1a2));
                c.drawCircle(e.toX,e.toY,radius,stroke(((int)(240*alpha)<<24)|0xffc360,3.5f));
                fx.stamp(c,FIRE,e.toX,e.toY+16,53+25*t,(1-t*t)*.95f);
                for(int i=0;i<9;i++) {
                    double a=i*Math.PI*2/9; float px=e.toX+(float)Math.cos(a)*radius*.84f;
                    float py=e.toY+(float)Math.sin(a)*radius*.84f;
                    c.drawLine(px-5,py-15,px,py,stroke(((int)(200*alpha)<<24)|0xffefbb,2.1f));
                } break;
            }
            case 5:
                fx.stamp(c,ROCKS,tx-5,e.toY+11,30+t*24,1-t);
                c.drawCircle(tx,e.toY,7+21*t,stroke(((int)(200*(1-t))<<24)|0xe66b43,2.6f)); break;
            case 6: // The mounted archer's longer teal-fletched shot reads distinctly from a watchtower volley.
                if(impactPhase>0) { fx.stamp(c,GLINT,tx,ty+10,21+14*pop,1-impactPhase); break; }
                c.drawLine(xx-20*dx/d,yy-20*dy/d,xx,yy,stroke(0xda36554a,3.3f));
                c.drawLine(xx-14*dx/d,yy-14*dy/d,xx,yy,stroke(0xfffdf4b3,1.7f));
                diamond(c,xx,yy,3.1f,3.1f,JADE); break;
            case 7:
                float delay=e.impactDelay+.05f;
                t=(e.maxLife-e.life-delay)/(e.maxLife-delay);
                if(t<0)break;
                fx.stamp(c,PUFF,e.x,e.y+5-t*10,17+20*t,.87f*(1-t*t));
                int dust = ((int)(190*(1-t))<<24)|0xc6aa79;
                for(int i=0;i<5;i++) {
                    double a=i*Math.PI*2/5;
                    float px=e.x+(float)Math.cos(a)*(4+8*t), py=e.y-2+(float)Math.sin(a)*(2+4*t)-t*5;
                    c.drawCircle(px,py,2-t,fill(dust));
                } break;
            case 8:
                float impact=4+4*t; int glint=((int)(230*(1-t))<<24)|0xffeab3;
                c.drawLine(tx-impact,ty+impact*.8f,tx+impact,ty-impact*.8f,stroke(glint,1.9f));
                c.drawLine(tx-2,ty-impact,tx+2,ty+impact,stroke(glint,1.2f)); break;
            case 9:
                fx.stamp(c,RALLY,tx,e.toY+6,37+17*t,1-t*t);
                c.drawOval(tx-21,ty+6,tx+21,ty+19,stroke(((int)(230*(1-t))<<24)|0x65f4c7,2));
                break;
            case Battle.Effect.BUILD:
                muster.stamp(c,0,x,e.y+13,53+32*(2*t-t*t),.91f*(1-t*t));
                if(t>.23f) fx.stamp(c,GLINT,e.x+10,e.y-38-10*t,24,1-t*t);
                break;
            case Battle.Effect.RAISE:
            case Battle.Effect.CROWN: {
                boolean crown=e.type==Battle.Effect.CROWN;
                float rise=2*t-t*t, foot=e.y-23-25*rise;
                float size=(crown?38:32)*(1-.3f*Math.max(0,1-t*6));
                muster.stamp(c,crown?2:1,x,foot,size,1-t*t*t);
                if(t>.18f)fx.stamp(c,GLINT,x-16,foot-6,16,1-t*t);
                if(crown && t>.32f)fx.stamp(c,GLINT,x+16,foot-17,21,1-t*t);
                break;
            }
            case Battle.Effect.SWITCH: {
                float arc=2*t-t*t, size=32+12*arc;
                c.save();
                c.translate(x,e.y-31-18*arc);
                c.rotate(135*arc);
                muster.stamp(c,3,0,size*.5f,size,1-t*t);
                c.restore();
                break;
            }
            case 11:
                float progress=t-length(dx,dy)*.002f;
                if(progress>0) {
                    float fade=Math.max(0,(1-t)*1.45f);
                    fx.stamp(c,FIRE,tx,e.toY+3,17+19*progress,fade);
                    c.drawLine(tx,ty-14,tx-6,ty-14-35*fade,stroke(((int)(Math.min(1,fade)*238)<<24)|0xffc450,2));
                }
                break;
            case 12: {
                float r=Battle.HERO_REACH[0]*(.56f+.44f*(2*t-t*t));
                c.drawCircle(e.x,e.y,r,stroke(((int)(150*(1-t))<<24)|0xffad62,1.8f));
                talents.stamp(c,0,e.x,e.y+r*.46f,r*2,1-t*t);
                break;
            }
            case 13: {
                // The fan of arrows leaves the rider behind the individual target tracers.
                c.save();c.translate(e.x+dx*.25f,e.y-28+dy*.25f);
                c.rotate((float)Math.toDegrees(Math.atan2(dy,dx))+27);
                talents.stamp(c,1,8+23*t,23,54+18*t,1-t*t);
                c.restore(); break;
            }
            case 14: case 15: {
                float ring=16+30*(2*t-t*t);
                talents.stamp(c,2,tx,e.toY+ring*.46f,2*ring,.97f*(1-t*t));
                if(e.type==15) {
                    float radius=Battle.DRUM_RADIUS*(2*t-t*t);
                    c.drawCircle(e.x,e.y,radius,stroke(((int)(210*(1-t*t))<<24)|0xffc54b,3));
                    talents.stamp(c,2,e.x,e.y+radius*.50f,radius*1.7f,.76f*(1-t*t));
                }
                break;
            }
            case 16:
                if(impactPhase>0) talents.stamp(c,3,tx,ty+14,22+14*pop,1-impactPhase);
                else {
                    c.save();c.translate(xx,yy-7);
                    c.rotate((float)Math.toDegrees(Math.atan2(dy,dx)));
                    talents.stamp(c,4,0,9,40,1); c.restore();
                }
                break;
            case 17: {
                float radius=Battle.ICE_RADIUS*Math.min(1,.6f+1.1f*t);
                c.drawCircle(tx,e.toY,radius,fill(((int)(72*(1-t))<<24)|0x7bb8fa));
                c.drawCircle(tx,e.toY,radius,stroke(((int)(220*(1-t))<<24)|0xcaeeff,2));
                talents.stamp(c,3,tx,e.toY+radius*.72f,2*radius,1-t*t);
                break;
            }
            case 18: {
                if(t<.39f)break;
                float u=(t-.39f)/.61f,r=61*(2*u-u*u);
                int a=(int)(220*(1-u))<<24;
                c.drawCircle(e.x,e.y,r,stroke(a|0x77331d,3));
                c.drawCircle(e.x,e.y,Math.max(0,r-1),stroke(a|0xffd567,1.7f));
                for(int i=0;i<7;i++) {
                    float angle=i*.8976f;
                    float rx=(float)Math.cos(angle),ry=(float)Math.sin(angle);
                    c.drawLine(e.x+rx*r*.67f,e.y+ry*r*.67f,e.x+rx*r,e.y+ry*r,stroke(a|0xffdc94,2));
                }
                break;
            }
            case 19: {
                float u=Math.min(1,t*3);
                float x0=e.x,y0=e.y-14;
                dy=e.toY-e.y;
                int alpha=(int)(252*(1-t*t))<<24;
                c.drawLine(x0,y0,x0+dx*u,y0+dy*u,stroke(alpha|0x164043,3.5f));
                for(int i=1;i<=7;i++) {
                    float step=i*u/7;
                    c.drawCircle(x0+dx*step,y0+dy*step,2.5f,stroke(alpha|0x9bffef,1.5f));
                }
                break;
            }
            case 20: {
                float u=Math.min(1,t*2.6f),r=3+4*u;
                float sx=x+dx*u,sy=y+dy*u-18*(float)Math.sin(Math.PI*u)-23*t;
                int fade=(int)(255*(1-t*t))<<24;
                c.drawCircle(sx,sy,r+3,fill(fade|0x167953));
                c.drawLine(sx-r,sy,sx+r,sy,stroke(fade|0xaaf488,3));
                c.drawLine(sx,sy-r,sx,sy+r,stroke(fade|0xf0ffb4,3));
                break;
            }
            default: break;
        }
    }

    // Small two-tone map glyphs retain their meaning during authoring if a painted plate is unavailable.
    private void silhouette(Canvas c,int piece) {
        if(piece<=2 || piece==8) {
            c.drawRoundRect(-14,-8,14,17,2,2,fill(0xff605744));
            c.drawRect(-10,-6,10,15,fill(0xffb89d69));
            if(piece==1) {
                c.drawLine(-12,7,11,-15,stroke(0xff483c33,4.6f)); c.drawCircle(12,-16,4,fill(0xff8b8971));
            } else if(piece==2) {
                c.drawCircle(-4,1,8,fill(0xff536964)); c.drawCircle(-4,1,4,stroke(GOLD,1.4f));
                c.drawLine(4,-2,15,-13,stroke(INK,2.4f));
            } else {
                tri(c,-20,-7,0,-22,20,-7,0xff3d5b56); c.drawLine(-19,-7,19,-7,stroke(0xffa0ad88,2.2f));
                c.drawRect(-5,3,5,17,fill(INK));
            }
            c.drawLine(-14,17,14,17,stroke(INK,2));
        } else {
            c.drawLine(-3,9,-7,18,stroke(INK,3.4f)); c.drawLine(3,9,6,18,p);
            tri(c,-10,10,-1,-12,9,10,piece==3?0xff328476:0xffac6a4c);
            c.drawCircle(1,-10,5.8f,fill(0xffd4a779)); tri(c,-6,-9,0,-18,7,-9,0xff4b5d5a);
            c.drawOval(2,-3,12,9,fill(piece==3?GOLD:0xffad8762));
            c.drawLine(-8,8,4,-18,stroke(0xff51564a,2));
        }
    }

    private Paint fill(int colour) { p.setStyle(Paint.Style.FILL); p.setColor(colour); return p; }
    private Paint stroke(int colour,float width) {
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(width); p.setColor(colour);
        p.setStrokeCap(Paint.Cap.ROUND); p.setStrokeJoin(Paint.Join.ROUND); return p;
    }
    private void tri(Canvas c,float ax,float ay,float bx,float by,float cx,float cy,int col) {
        brush.reset(); brush.moveTo(ax,ay); brush.lineTo(bx,by); brush.lineTo(cx,cy); brush.close(); c.drawPath(brush,fill(col));
    }
    private void diamond(Canvas c,float x,float y,float w,float h,int col) {
        brush.reset(); brush.moveTo(x,y-h); brush.lineTo(x+w,y); brush.lineTo(x,y+h); brush.lineTo(x-w,y);
        brush.close(); c.drawPath(brush,fill(col));
    }
    private static float length(float x,float y) { return (float)Math.sqrt(x*x+y*y); }
}
