package kr.sanseong.game;

import java.util.ArrayList;
import java.util.List;

/** Deterministic battle simulation. Coordinates are in a 960 × 480 battlefield. */
public final class Battle {
    public enum Phase { PREP, WAVE, WON, LOST }

    public static final int CAMP=3, THUNDER=4;
    // Save files contain the actual structure id. Quick build slots may be reordered freely.
    static final int EMBER=5, BREEZE=6, LUNAR=7, BRIAR=8, RESONANCE=9;
    static final int QUICK_COUNT=5;
    /** The first five shortcuts stay identical for old installs. Restore the whole strip or none of it. */
    static final class Lineup {
        private final int[] ids=new int[QUICK_COUNT];
        Lineup(String code) {
            if(code!=null && code.length()==QUICK_COUNT) {
                int seen=0;
                for(int i=0;i<ids.length;i++) {
                    int n=code.charAt(i)-'0';
                    if(n<0 || n>=TOWER_NAMES.length || (seen&(1<<n))!=0)break;
                    ids[i]=n; seen|=1<<n;
                    if(i==ids.length-1)return;
                }
            }
            reset();
        }
        void reset() { for(int i=0;i<ids.length;i++)ids[i]=i; }
        static Lineup suggested(int front,Mode mode) {
            // The first two slots form an affordable opening. Protect the two separate approaches
            // in a siege, and field the lightning tower early on the last frontier.
            switch(front) {
                case 1:return new Lineup(mode==Mode.SIEGE?"20864":"02638");
                case 2:return new Lineup("51478"); // expose the healer and hold the column
                case 3:return new Lineup(mode==Mode.CAMPAIGN?"07459":mode==Mode.SIEGE?"04985":
                        mode==Mode.NIGHT?"08479":"04879");
                default:return new Lineup("05138");
            }
        }
        int get(int slot) {return ids[slot];}
        int slot(int type) {
            for(int i=0;i<ids.length;i++)if(ids[i]==type)return i;
            return -1;
        }
        boolean put(int pos,int kind) {
            if(pos<0 || pos>=ids.length || kind<0 || kind>=TOWER_NAMES.length || ids[pos]==kind)return false;
            int existing=slot(kind);
            if(existing>=0)ids[existing]=ids[pos];
            ids[pos]=kind;
            return true;
        }
        String code() {
            StringBuilder b=new StringBuilder(ids.length);
            for(int n:ids)b.append(n);
            return b.toString();
        }
    }
    private Lineup shortcuts=new Lineup(null);
    void shortcuts(Lineup value) { if(value!=null)shortcuts=value; }
    static final String[] GUARDIANS={"주작","백호","청룡","현무"};
    enum Signal {
        BEACON("봉화","범위 타격","주변을 타격하고 잠시 멈춥니다.",SKILL_RADIUS,1),
        BIRD(GUARDIANS[0],"화염 폭발","좁은 길목에 모인 적에게 강합니다.",78,1.6f),
        TIGER(GUARDIANS[1],"낙인","적이 4초간 피해를 30% 더 받습니다.",98,.85f),
        DRAGON(GUARDIANS[2],"밀어내기","넓은 곳의 적을 밀어냅니다. 대장은 덜 밀립니다.",132,.60f),
        TORTOISE(GUARDIANS[3],"발 묶기","2.6초간 멈춥니다. 대장은 1.2초간 멈춥니다.",116,.55f);
        final String name,role,hint;
        final float radius,power;
        Signal(String name,String role,String hint,float radius,float power) {
            this.name=name;this.role=role;this.hint=hint;this.radius=radius;this.power=power;
        }
        int guardian() {return ordinal()-1;}
    }
    private Signal signal=Signal.BEACON;
    Signal signal() {return signal;}
    // Like sound or game speed this is a player preference. The cooldown belongs to the save.
    boolean equip(Signal next) {
        if(next==null || phase!=Phase.PREP)return false;
        signal=next;return true;
    }
    static final int GUARDIAN_LIMIT=2;
    // Only posts manned during combat count. Keep the union over every wave
    // so selling before a save or after a volley cannot erase deployment history.
    private int deployed;
    private int occupied() {
        int mask=0;
        for(int i=0;i<towers.length;i++)if(towers[i]!=null)mask|=1<<i;
        return mask;
    }
    int postCount() {return Integer.bitCount(deployed|occupied());}
    boolean newPost(int pad) {return validPad(pad) && (deployed&(1<<pad))==0 && towers[pad]==null;}
    boolean canEarnGuardian() {
        return mode==Mode.CAMPAIGN && lives==maxLives && Integer.bitCount(deployed)<=GUARDIAN_LIMIT;
    }
    boolean earnedGuardian() { return phase==Phase.WON && canEarnGuardian() && postCount()<=GUARDIAN_LIMIT; }
    public static final String[] TOWER_NAMES = {"활루", "투석대", "쇠사슬대", "수비영", "뇌전탑",
            "불새단", "바람루", "달빛대", "가시목", "큰북루"};
    public static final String[] TOWER_HINTS = {"빠른 사격 · 단일", "범위 타격 · 장갑 관통", "발 묶기 · 감속", "창병 자동 배치 · 길목 저지", "두 길을 잇는 번개",
            "화상 3회", "적을 뒤로 밀기", "낙인 · 받는 피해 +30%", "길 위에 가시밭", "주변 아군 가속"};
    static final String[] TEACHING={
        "빠른 사격으로 기병을 노리고 겹방패를 벗깁니다.","주변까지 타격합니다. 중장병에게 강합니다.",
        "적을 늦춰 아군이 더 오래 공격하게 합니다.","창병을 보내 길목을 지킵니다. 집결지를 옮길 수 있습니다.",
        "다른 길의 적에게 먼저 번개를 잇습니다.","0.4초마다 세 번 더 탑니다. 화상은 겹치지 않습니다.",
        "적을 뒤로 밉니다. 대장은 짧게 밀립니다.","낙인이 있는 적은 받는 피해가 30% 늘어납니다.",
        "가시밭이 적을 늦추고 0.5초마다 피해를 줍니다.","공격 진지와 창병의 공격 속도가 18% 오릅니다."};
    public static final int DRUMMER=2, FROST=3, FALCON=4, WARDEN=5;
    public static final int LOTUS=6, LANTERN=7;
    public static final String[] HERO_NAMES = {"장검장", "궁기장", "군고장", "설화랑", "매사냥꾼", "현무장", "연화", "도깨비장"};
    public static final String[] HERO_ROLE = {"근접 저지", "원거리 기동", "진지 가속", "무리 감속","정예 추적","길목 사수","창병 회복","적 기술 봉인"};
    public static final String[] HERO_SKILL = {"회전 베기","세 갈래 활","진군의 북","서리바람","매의 낙인","방패 파동","연꽃 이슬","도깨비불"};
    public static final String[] HERO_HINTS = {
            "가까운 적을 붙잡습니다. 네 번째 공격은 장수 주위의 적을 함께 벱니다.",
            "빠르게 이동해 멀리서 쏩니다. 네 번째 공격은 적 셋을 겨냥합니다.",
            "북을 칠 때마다 충격파로 공격합니다. 네 번째 타격은 주변 진지와 창병의 공격을 2초간 재촉합니다.",
            "눈꽃을 날려 앞선 적을 늦춥니다. 네 번째 공격은 표적 주위의 적까지 얼립니다.",
            "먼 곳의 대장과 특수병을 먼저 노립니다. 네 번째 공격에 맞은 적은 3초 동안 피해를 30% 더 받습니다.",
            "방패로 선두를 멈춥니다. 네 번째 공격은 주위의 적을 밀어냅니다. 대장은 덜 밀립니다.",
            "이슬로 공격합니다. 네 번째 공격은 표적 주변도 타격하고 연화 근처 창병의 체력을 3씩 회복합니다.",
            "주변 특수병은 2초, 대장은 1초간 기술을 못 씁니다. 겹방패도 뚫습니다. 정예를 먼저 노립니다."};
    static final float[] HERO_REACH = {77,157,112,138,183,70,146,151};
    private static final float[] HERO_RELOAD = {.79f,.63f,.77f,.75f,.83f,.82f,.71f,.80f};
    static final float LOTUS_REACH=154, BLOSSOM_RADIUS=60, SILENCE_RADIUS=74;
    private static float reloadLimit(int type) {
        // Older checkpoints admitted .8 seconds for every role.
        return Math.max(.8f,HERO_RELOAD[type]);
    }
    static final float PUSH_RADIUS=86;
    static final float DRUM_RADIUS=148, ICE_RADIUS=64;
    static final float ENEMY_DRUM_RADIUS=115;
    static final int VANGUARD=4, ADEPT=5, BEAST=6, TROOP_TYPES=7;
    static final float BELL_RANGE=108,DUSK_RANGE=115,PEARL_RANGE=91;
    static final String[] ADEPTS={"종지기","비연","옥술사","등지기"};
    static final String[] BEASTS={"삼미호","까치령","옥거북","불멧돼지"};
    static final String[] ADEPT_TRAITS={"가까운 진지 한 곳을 잠시 멈춥니다.","순간 이동으로 창병을 지나칩니다.",
            "다친 동료에게 방패 한 겹을 줍니다.","근처 진지의 공격 속도를 낮춥니다."};
    static final String[] BEAST_TRAITS={"체력이 절반이면 재빨리 달아납니다.","날아오르면 창병을 지나칩니다.",
            "3초마다 등껍질로 한 번 막습니다.","달리며 속도를 높입니다."};
    static final String[] ADEPT_COUNTER={"창병으로 종소리 차단","감속으로 도약 저지","정예 우선으로 조준","등지기 집중 공격"};
    static final String[] BEAST_COUNTER={"절반 전 집중 공격","감속시켜 착지 유도","빠른 연타로 공략","감속으로 질주 차단"};
    static final String[] SPECIALISTS={"기수","전령","의관","철갑병"};
    static final String[] VANGUARD_TRAITS={
            "기수는 주변 적을 보호합니다.","전령은 자주 질주합니다.",
            "의관은 다친 적을 치료합니다.","철갑병은 두 번 막습니다."};
    static final int AURA_RADIUS=88;
    // One local order per wave, occupying the scout slot while the army is on the road.
    enum Aid {
        HORN("나팔","아군 전체의 공격을 3초간 재촉합니다.","공격 가속 3초"),
        WIND("돌풍","4초간 적을 늦추고 기병 돌진을 막습니다.","돌진 차단 4초"),
        TIDE("급류","진입한 적을 밀어냅니다. 대장은 덜 밀립니다.","적 밀어내기"),
        FIRE("불비","대장부터 체력이 높은 적 셋을 노립니다.","강적 3명 타격");
        final String title,hint,brief;
        Aid(String title,String hint,String brief) { this.title=title; this.hint=hint; this.brief=brief; }
    }
    private static final Aid[] LOCAL_AID={Aid.HORN,Aid.WIND,Aid.TIDE,Aid.FIRE};
    static Aid localAid(int front) { return LOCAL_AID[front]; }
    public static final int[] BUILD_COST = {48, 72, 54, 62, 68, 60, 58, 56, 64, 66};
    public static final int MAX_LEVEL = 3;
    static final String[] SPECIAL={"두 표적","충격 정지","연쇄 감속","창병 3명","연쇄 번개",
            "불길 확산","회오리","달무리","가시 덤불","대열 고취"};
    static final String[] SPECIAL_HINT={"서로 다른 두 적에게 사격합니다.","범위 안의 적을 잠깐 멈춥니다.",
            "가까운 적 둘까지 함께 늦춥니다.","창병 세 명이 길목을 지킵니다.","다른 길을 우선해 최대 네 적에게 번개를 잇습니다.",
            "근처 두 적에게도 불이 옮겨붙습니다.","주변 두 적도 함께 밀어냅니다.",
            "주변 두 적에게도 낙인을 새깁니다.","넓은 가시밭이 최대 3초간 남습니다. 새로 쏘면 옮겨 갑니다.",
            "주변 공격 진지와 창병의 공격 속도가 36% 오릅니다."};
    static final String[] ALTERNATE={"집중 사격","강타","빙결","방패 진형","낙뢰",
            "백열","맞바람","일식","옭아매기","진동파"};
    static final String[] TACTIC_SUMMARY={"두 적 사격","주변 기절","두 번 연쇄","창병 3명","최대 4명",
            "화상 3명","밀기 3명","낙인 3명","가시밭 3초","공격 속도 +36%"};
    static final String[] ALT_SUMMARY={"한 적 집중","한 적 강타","한 적 빙결","지구력 두 배","한 적 집중",
            "화상 두 배","멀리 밀기","낙인 시 강타","한 적 저지","주변 타격"};
    static final String[] ALTERNATE_HINT={"한 적에게 1.5배 피해를 줍니다.","범위와 기절을 포기하고 한 적에게 1.8배 피해를 줍니다.",
            "한 적을 얼립니다. 대장은 잠깐만 멈춥니다.","창병의 공격력이 절반이 되고 두 배 오래 버팁니다.",
            "연쇄 대신 한 적에게 2배 피해를 줍니다.",
            "한 적에게 화상 피해를 두 배로 줍니다.","한 적을 더 멀리 밀고 피해를 40% 더 줍니다.",
            "낙인이 있으면 두 배로 공격한 뒤 지우고, 없으면 새깁니다.",
            "가시밭 대신 한 적을 1.2초 붙잡습니다. 대장은 0.4초입니다.",
            "가속 대신 표적 주변을 울려 함께 타격합니다."};
    public static final float SKILL_RADIUS = 110f, SKILL_COOLDOWN = 15f;
    private static final float STEP = 1f / 60f;
    private static final float[] RANGE = {151, 149, 133, 134, 143, 144, 138, 172, 134, 156};
    private static final float[] RELOAD = {0.66f, 1.65f, 0.95f, 6.2f, 1.28f, 1.24f, 1.52f, 1.14f, 1.65f, 1.37f};
    private static final float[] DAMAGE = {13, 26, 7, 8, 17, 11, 15, 11, 13, 10};
    static final float ARC_REACH=139;

    // Authored sorties. Each digit is a unit in the actual order seen by the scout.
    // 0 foot, 1 rider, 2 armor, 3 commander, 4 local specialist, 5 adept, 6 spirit beast.
    // Preserve lengths and boss positions. Old checkpoints depend on the number of arrivals.
    private static final String[][] CAMPAIGNS={
        {"000100","00120010","0124010201","1205403010021"},
        {"1101101","011011111","01141110211","1111451011221","2011411131014211"},
        {"22012201","0110022222","002122420222","22514222014222","22012452322142022"},
        {"002102012","02122012202","2142002111022","201422150242211","12104222502104211","21024251023242200221"}
    };
    private static final String[] SORTIES = {
        "0022450012232205142112", "10114121153111121405111",
        "202254102230221245022221", "1202411512220322142512211"
    };
    private static final int[] SORTIE_STORES = {305,322,375,430};

    // Every wave is a pair of independent queues, upper road first. Each digit is one troop.
    private static final String[][][] RAIDS={
        {{"0001240021","06110"},{"00226","11002410122"},{"002423220","1161020411"}},
        {{"1110420111","102161"},{"211161","011212041121"},{"1102141101","62413112101"}},
        {{"00221420102","0222611"},{"2612221","220014202122"},{"201240320201","01262124221"}},
        {{"120211420121","22261101"},{"21216201","0122410210221"},{"1212410211201","262143221221"}}
    };

    // The two fronts meet at the inner keep. Reconnaissance and the spawner share the same queues.
    private static final String[][][] SIEGES={
        {{"001152420011","0112002"},{"11222611","00204222104021"},
         {"0224105022121","11102241162"},{"02422130242102","205441021212"}},
        {{"111104110","021154210111"},{"10124111216411","211120101"},
         {"115102414201","01114621121114"},{"1121521411011","12410131141121"}},
        {{"02122042021201","02225211"},{"202164212","222104201220221"},
         {"222241102121","522021412264221"},{"2422213224202121","25242012112212"}},
        {{"221412211","51124221102211"},{"1222142241112261","1122204210"},
         {"02214152212041","114201222416211"},{"212242211122140","12241232145122211"}}
    };

    // The defence and the scout read the same departure lists.
    static final int CARGO_PER_WAVE=3,CARGO_VALUE=10;
    static final float LAMP_RADIUS=131,ESCORT_RADIUS=116;
    private static final String[][] CONVOYS={
        {"06011402111002","20141222601100211","62142210324122016021"},
        {"116141101102112","0614121102421111010","112424112316114210112"},
        {"0122422610212201","06244221002121612221","22421216422322104212022"},
        {"01104212221161420","122414222610112214221","122421424113222441162122"}
    };
    private static final String[][][] NIGHTFALL={
        {{"0120406122","11104000"},{"211122051120","0022414011"},
         {"102620420211","2224115112221"},{"115424230210022","0221140041101"}},
        {{"111161101241","20114211"},{"0011214011","11212245111221"},
         {"1122221411611","2041210511141"},{"11221042412111","1104211314115121"}},
        {{"222440021012","0612142011"},{"02252211420","12420221411021"},
         {"202421262204121","0224212215022"},{"2214523212024101","2244111221102242"}},
        {{"221141111211","10221462111"},{"11022121411451","2024102121221"},
         {"211412261421122","02422121151422"},{"1114421222412012","212421232214512121"}}
    };

    public enum Mode {
        CAMPAIGN("전역","front.","SG3"), SHOWDOWN("결전","sortie.","SD1"), PINCER("협공","pincer.","SP1"),
        SIEGE("포위전","ring.","SR1"), CONVOY("호송전","cart.","SC1"), NIGHT("야습전","moon.","SN1");
        final String title, key, code;
        Mode(String title,String key,String code) { this.title=title; this.key=key; this.code=code; }
        boolean paired() { return this==PINCER || this==SIEGE || this==NIGHT; }
        boolean sideStory() { return this==CONVOY || this==NIGHT; }
        String tacticCode() { return this==CAMPAIGN?"SG4":this==SHOWDOWN?"SD2":this==PINCER?"SP2":code; }
    }

    /** The two approaches share a gate but have independent distances and normals. */
    public static final class Road {
        final float[][] path;
        final float pathLength;
        final float[] ends;
        private final float[] normalX, normalY;
        Road(float[][] path) {
            this.path = roundBends(path);
            int count=this.path.length;
            ends=new float[count]; normalX=new float[count]; normalY=new float[count];
            for (int i=0;i<count;i++) {
                float[] p=this.path[i], before=this.path[Math.max(0,i-1)], after=this.path[Math.min(count-1,i+1)];
                float incoming=distance(before[0],before[1],p[0],p[1]);
                float outgoing=distance(p[0],p[1],after[0],after[1]);
                float dx=(p[0]-before[0])/Math.max(.001f,incoming)+(after[0]-p[0])/Math.max(.001f,outgoing);
                float dy=(p[1]-before[1])/Math.max(.001f,incoming)+(after[1]-p[1])/Math.max(.001f,outgoing);
                float length=(float)Math.hypot(dx,dy);
                normalX[i]=-dy/length; normalY[i]=dx/length;
                if(i>0) ends[i]=ends[i-1]+incoming;
            }
            pathLength = ends[ends.length - 1];
        }

        private static float[][] roundBends(float[][] survey) {
            List<float[]> route=new ArrayList<>();
            route.add(survey[0]);
            for(int i=1;i<survey.length-1;i++) {
                float[] a=survey[i-1], b=survey[i], c=survey[i+1];
                float in=Math.min(.4f,44f/distance(a[0],a[1],b[0],b[1]));
                float out=Math.min(.4f,44f/distance(b[0],b[1],c[0],c[1]));
                float x0=b[0]+(a[0]-b[0])*in, y0=b[1]+(a[1]-b[1])*in;
                float x1=b[0]+(c[0]-b[0])*out, y1=b[1]+(c[1]-b[1])*out;
                for(int step=0;step<=6;step++) {
                    float t=step/6f, u=1-t;
                    route.add(new float[]{u*u*x0+2*u*t*b[0]+t*t*x1,u*u*y0+2*u*t*b[1]+t*t*y1});
                }
            }
            route.add(survey[survey.length-1]);
            return route.toArray(new float[0][]);
        }
        float nearestRoad(float x,float y,float[] point,float best) {
            for(int i=1;i<path.length;i++) {
                float[] a=path[i-1], b=path[i];
                float dx=b[0]-a[0],dy=b[1]-a[1];
                float t=Math.max(0,Math.min(1,((x-a[0])*dx+(y-a[1])*dy)/(dx*dx+dy*dy)));
                float px=a[0]+t*dx,py=a[1]+t*dy,dist=(x-px)*(x-px)+(y-py)*(y-py);
                if(dist>=best) continue;
                best=dist; point[0]=px; point[1]=py;
                point[2]=normalX[i-1]+(normalX[i]-normalX[i-1])*t;
                point[3]=normalY[i-1]+(normalY[i]-normalY[i-1])*t;
            }
            return best;
        }
    }

    public static final class Stage {
        public final String title, faction, region, description, bossName, bossHint;
        public final int year, waves;
        public final float[][] path, pads;
        public final float pathLength;
        final Road[] roads;
        Stage(String title,String faction,String region,int year,String description,
              String bossName,String bossHint,int waves,float[][] path,float[][] pads) {
            this(title,faction,region,year,description,bossName,bossHint,waves,pads,new Road[]{new Road(path)});
        }
        private Stage(String title,String faction,String region,int year,String description,
                      String bossName,String bossHint,int waves,float[][] pads,Road[] roads) {
            this.title=title; this.faction=faction; this.region=region; this.year=year;
            this.description=description; this.bossName=bossName; this.bossHint=bossHint;
            this.waves=waves; this.pads=pads; this.roads=roads;
            path=roads[0].path; pathLength=roads[0].pathLength;
        }
        void nearestRoad(float x,float y,float[] point) {
            float best=Float.POSITIVE_INFINITY;
            for(Road road:roads)best=road.nearestRoad(x,y,point,best);
        }
    }

    public static final Stage[] STAGES = {
        new Stage("남녘의 봉화", "백제", "평양성 외곽", 371,
                "피란 행렬이 지나갈 때까지 남쪽 고개를 지켜라.",
                "방패 대장", "큰 방패는 화살을 튕긴다. 투석대로 대열을 깨뜨려라.", 4,
                new float[][] {{22,260},{135,257},{210,316},{345,316},{410,174},{504,140},{620,155},{700,265},{806,280},{938,220}},
                new float[][] {{165,208},{278,248},{348,377},{447,235},{524,84},{611,221},{753,321},{833,200}}),
        new Stage("바람의 관문", "신라", "죽령 북쪽", 551,
                "고갯길을 달리는 기병이 초소를 돌파하기 전에 발을 묶어라.",
                "산길 기병장", "기병장은 주기적으로 질주한다. 굽이에 감속 진지를 세워라.", 5,
                new float[][] {{23,160},{154,157},{241,224},{236,309},{328,360},{421,308},{470,196},{543,145},{657,151},{737,228},{846,217},{936,289}},
                new float[][] {{142,220},{292,264},{335,299},{409,374},{451,148},{555,204},{686,234},{847,154}}),
        new Stage("강을 건넌 북소리", "수", "살수 물목", 612,
                "여울에서 흩어진 수나라 군사가 북소리에 다시 뭉친다. 좁은 강둑을 지켜라.",
                "군고 지휘관", "북소리가 가까운 부대의 걸음을 재촉한다. 뭉친 대열을 노려라.", 5,
                new float[][] {{24,319},{149,329},{218,254},{190,165},{289,118},{390,137},{458,242},{526,302},{648,309},{728,219},{829,177},{936,208}},
                new float[][] {{141,261},{266,193},{300,65},{375,202},{466,315},{598,244},{695,337},{805,244}}),
        new Stage("성벽의 마지막 불", "당", "안시성 앞길", 645,
                "성문이 열리면 물러설 곳이 없다. 마지막 공성 수레까지 막아라.",
                "철갑 충차", "충차가 반파되면 돌진한다. 성문 앞에 예비 화력을 남겨라.", 6,
                new float[][] {{23,223},{139,214},{207,147},{331,137},{421,206},{385,309},{463,355},{570,342},{647,246},{737,215},{815,280},{937,275}},
                new float[][] {{153,147},{271,202},{353,77},{331,296},{466,264},{564,278},{693,173},{788,338}})
    };

    private static Stage pass(int front,String title,String region,float[][] road,float[][] sites) {
        Stage parent=STAGES[front];
        return new Stage(title,parent.faction,region,parent.year,"단 한 명도 통과시키지 마세요.",
                parent.bossName,parent.bossHint,1,road,sites);
    }
    /** Each last stand takes place on a separate approach to the same fortress. */
    public static final Stage[] PASSES={
        pass(0,"노을의 나루","대동강 나루",
                new float[][] {{23,177},{161,177},{241,118},{332,149},{318,262},{413,341},{523,346},{594,260},{576,170},{665,117},{773,150},{785,251},{852,289},{939,289}},
                new float[][] {{146,238},{241,205},{381,118},{402,242},{526,184},{633,313},{707,215},{858,220}}),
        pass(1,"꽃비 내리는 재","매화 고개",
                new float[][] {{24,274},{156,271},{242,200},{361,211},{407,114},{539,133},{570,220},{485,300},{564,363},{698,333},{736,230},{848,173},{938,173}},
                new float[][] {{144,201},{314,153},{336,289},{462,204},{554,296},{637,181},{672,260},{830,253}}),
        pass(2,"물안개의 북소리","갈대섬",
                new float[][] {{23,213},{150,215},{218,127},{340,127},{450,129},{521,193},{474,288},{544,336},{745,336},{796,243},{847,208},{938,206}},
                new float[][] {{127,152},{267,197},{267,73},{430,210},{563,255},{590,157},{732,252},{848,310}}),
        pass(3,"눈보라 속 등불","안시성 북문",
                new float[][] {{23,248},{141,250},{197,138},{310,125},{409,216},{359,302},{439,353},{582,309},{612,152},{727,126},{796,255},{938,254}},
                new float[][] {{121,164},{252,195},{307,272},{487,264},{436,141},{681,214},{724,309},{865,183}})
    };

    private static Stage pincer(int front,String title,String region,float[][] high,float[][] low,float[][] pads) {
        Stage parent=STAGES[front];
        return new Stage(title,parent.faction,region,parent.year,"두 길에서 동시에 진군한다. 정찰로 병력이 몰리는 길을 확인하라.",
                parent.bossName,parent.bossHint,3,pads,new Road[]{new Road(high),new Road(low)});
    }
    public static final Stage[] PINCERS={
        pincer(0,"포구의 두 불빛","대동강 어귀",
                new float[][] {{23,142},{161,145},{233,222},{365,207},{414,105},{536,92},{630,165},{700,158},{800,167},{859,231},{938,231}},
                new float[][] {{23,325},{140,326},{225,273},{309,278},{388,358},{492,342},{539,233},{648,257},{730,352},{809,349},{858,231},{938,231}},
                new float[][] {{146,216},{281,151},{366,273},{458,178},{571,286},{651,214},{749,285},{826,123}}),
        pincer(1,"석굴의 메아리","죽령 석문",
                new float[][] {{23,194},{139,195},{189,94},{301,101},{365,215},{461,208},{523,153},{593,94},{722,99},{775,178},{824,215},{938,235}},
                new float[][] {{23,286},{128,292},{194,344},{307,317},{402,274},{494,293},{520,361},{639,354},{695,221},{793,314},{845,256},{938,235}},
                new float[][] {{130,245},{234,175},{309,246},{450,144},{517,231},{608,286},{696,151},{820,354}}),
        pincer(2,"붉은 모래바람","요동성 협곡",
                new float[][] {{23,130},{121,132},{178,216},{318,218},{376,120},{476,103},{563,193},{667,164},{710,100},{835,136},{857,221},{937,240}},
                new float[][] {{23,338},{142,347},{233,277},{355,285},{435,356},{552,318},{626,232},{737,268},{791,353},{861,302},{937,240}},
                new float[][] {{125,259},{261,157},{337,358},{417,211},{522,247},{621,310},{742,208},{823,256}}),
        pincer(3,"달빛 아래의 봉화","안시성 서문",
                new float[][] {{23,200},{115,202},{197,106},{289,104},{352,212},{456,218},{518,110},{670,101},{764,186},{843,196},{938,237}},
                new float[][] {{23,326},{166,337},{210,221},{267,205},{341,312},{453,345},{534,262},{645,196},{698,311},{787,360},{855,265},{938,237}},
                new float[][] {{127,269},{241,155},{369,125},{382,274},{532,198},{620,295},{710,205},{786,264}})
    };
    enum Lord {
        SUN(700,"태양 장군","첫 네 번의 공격 차단","나팔로 활루를 재촉해 방패 네 겹을 깨세요."),
        TIGER(740,"백호 장군","감속으로 질주 차단","돌풍이나 쇠사슬대로 질주를 끊으세요."),
        WATER(650,"물의 도사","주위 부대를 주기적으로 회복","물결이 차오를 때 급류로 회복을 끊으세요."),
        BOAR(1130,"적각 장군","체력 절반부터 무리 돌진","돌진할 때 불비로 대장을 멈추세요.");
        final String title,summary,hint;
        final int health;
        Lord(int health,String title,String summary,String hint) {
            this.health=health; this.title=title; this.summary=summary; this.hint=hint;
        }
    }
    static final Lord[] LORDS=Lord.values();
    static final float HEAL_PERIOD=3.5f,HEAL_RANGE=70;
    private static Stage siege(int front,String title,String region,float[][] west,float[][] east,float[][] pads) {
        Stage parent=STAGES[front];
        return new Stage(title,parent.faction,region,parent.year,"서쪽과 동쪽에서 포위한 적을 막아라.",
                LORDS[front].title,LORDS[front].hint,SIEGES[front].length,pads,new Road[]{new Road(west),new Road(east)});
    }
    static final Stage[] RINGS={
        siege(0,"성안의 봄","평양성 안뜰",
                new float[][] {{22,175},{110,182},{144,317},{256,347},{315,299},{266,203},{169,177},{222,90},{383,100},{387,202},{330,272},{401,331},{480,266}},
                new float[][] {{938,315},{814,319},{808,192},{877,98},{696,103},{600,163},{670,245},{726,205},{739,303},{648,361},{555,321},{480,266}},
                new float[][] {{299,150},{223,269},{76,256},{732,173},{403,258},{663,293},{563,224},{863,254}}),
        siege(1,"구름 위의 산성","죽령 산마루",
                new float[][] {{22,243},{114,244},{161,103},{287,96},{296,200},{184,199},{184,315},{308,382},{409,349},{331,265},{355,154},{440,146},{480,260}},
                new float[][] {{938,209},{862,202},{831,325},{705,367},{616,332},{663,250},{755,246},{772,131},{674,83},{549,131},{567,219},{480,260}},
                new float[][] {{233,151},{232,261},{86,159},{746,305},{409,280},{653,170},{550,299},{846,138}}),
        siege(2,"갈대밭의 성채","살수 둔치",
                new float[][] {{22,300},{130,299},{140,178},{93,101},{249,116},{345,94},{365,202},{267,179},{206,272},{304,353},{427,335},{384,220},{480,268}},
                new float[][] {{938,174},{838,177},{818,292},{866,353},{697,349},{621,305},{734,228},{762,101},{602,108},{530,152},{605,215},{480,268}},
                new float[][] {{283,256},{200,173},{78,220},{741,291},{404,161},{619,177},{532,320},{834,123}}),
        siege(3,"별을 지키는 밤","안시성 내성",
                new float[][] {{23,167},{152,161},{211,94},{333,104},{309,190},{220,210},{184,318},{88,315},{135,374},{340,351},{382,259},{351,179},{430,176},{480,266}},
                new float[][] {{937,290},{816,314},{700,276},{721,202},{857,174},{787,89},{624,110},{658,224},{597,302},{697,370},{560,357},{480,266}},
                new float[][] {{254,152},{260,285},{116,228},{760,239},{419,319},{560,134},{577,234},{872,225}})
    };
    private static Stage convoy(int front,String title,String region,float[][] path,float[][] pads) {
        Stage p=STAGES[front];
        return new Stage(title,p.faction,region,p.year,"수레 곁에서 군량을 호위하세요.",p.bossName,p.bossHint,
                CONVOYS[front].length,path,pads);
    }
    private static Stage watch(int front,String title,String region,float[][] high,float[][] low,float[][] pads) {
        Stage p=STAGES[front];
        return new Stage(title,p.faction,region,p.year,"장수의 등불로 진지의 공격을 재촉하세요.",p.bossName,p.bossHint,
                NIGHTFALL[front].length,pads,new Road[]{new Road(high),new Road(low)});
    }
    static final Stage[] CARAVANS={
        convoy(0,"진달래 고개","붉은 들판",
                new float[][] {{22,213},{120,212},{179,120},{326,130},{393,239},{310,331},{447,370},{555,276},{512,175},{637,107},{734,119},{778,243},{862,274},{938,236}},
                new float[][] {{169,241},{265,199},{312,266},{447,181},{479,265},{642,219},{695,282},{817,164}}),
        convoy(1,"약초꾼의 부탁","대숲 벼랑",
                new float[][] {{22,265},{143,270},{185,353},{330,345},{363,241},{267,214},{290,102},{445,100},{529,181},{490,318},{622,351},{688,263},{658,166},{809,129},{848,234},{938,234}},
                new float[][] {{130,212},{264,279},{385,168},{438,290},{557,117},{614,236},{742,192},{813,302}}),
        convoy(2,"하얀 소금길","살수 염전",
                new float[][] {{22,184},{170,180},{254,97},{354,173},{317,294},{205,332},{222,333},{471,302},{486,161},{595,109},{677,163},{647,280},{747,331},{819,215},{938,221}},
                new float[][] {{172,250},{271,181},{401,108},{391,257},{545,288},{583,196},{742,145},{852,299}}),
        convoy(3,"모래바람 속으로","요동 벌판",
                new float[][] {{22,240},{149,244},{184,133},{299,87},{394,184},{332,268},{355,363},{516,344},{516,237},{486,153},{615,105},{704,226},{678,328},{796,327},{842,222},{938,220}},
                new float[][] {{248,165},{229,302},{323,170},{424,279},{584,184},{601,290},{782,167},{759,271}})
    };
    static final Stage[] WATCHES={
        watch(0,"달을 담은 연못","연꽃 방죽",
                new float[][] {{22,173},{117,177},{175,103},{314,118},{361,224},{501,200},{532,85},{696,104},{729,188},{848,173},{938,239}},
                new float[][] {{22,293},{182,304},{252,217},{355,352},{488,360},{555,263},{671,231},{711,350},{823,344},{938,239}},
                new float[][] {{175,226},{262,164},{248,313},{454,133},{472,283},{626,165},{625,328},{802,259}}),
        watch(1,"별을 잇는 고개","죽령 별길",
                new float[][] {{23,161},{171,154},{268,245},{388,177},{451,88},{549,113},{601,199},{741,191},{826,126},{938,230}},
                new float[][] {{23,335},{161,327},{179,231},{248,230},{354,361},{522,362},{566,277},{728,294},{807,355},{938,230}},
                new float[][] {{124,252},{256,151},{253,315},{419,278},{510,200},{667,119},{662,371},{839,238}}),
        watch(2,"푸른 불씨","강안 대장간",
                new float[][] {{22,188},{127,193},{191,114},{333,102},{435,243},{544,205},{586,104},{708,108},{755,226},{862,157},{938,252}},
                new float[][] {{22,327},{139,334},{225,230},{357,254},{391,353},{541,360},{639,226},{730,265},{813,357},{938,252}},
                new float[][] {{106,260},{257,172},{287,324},{413,128},{495,297},{645,164},{703,341},{818,242}}),
        watch(3,"등불이 남은 밤","안시성 성곽",
                new float[][] {{22,176},{137,180},{196,101},{319,108},{431,212},{502,119},{650,102},{702,202},{777,155},{864,217},{938,242}},
                new float[][] {{22,299},{146,303},{221,215},{344,210},{364,337},{499,375},{606,246},{702,274},{752,363},{845,308},{938,242}},
                new float[][] {{113,246},{251,161},{284,301},{426,277},{505,211},{622,165},{646,337},{793,255}})
    };
    static final int MAP_COUNT=STAGES.length*Mode.values().length;

    public static final class Tower {
        public final int type;
        public final float x, y;
        public int level = 1;
        public boolean eliteFirst, alternate;
        public float aimX, aimY, flash;
        float stunned;
        boolean dim;
        private float reload;
        private int spent;
        public int detachment() { return type==CAMP ? level : 0; }
        String tactic() { return (alternate ? ALTERNATE : SPECIAL)[type]; }
        String nextTactic() { return (alternate ? SPECIAL : ALTERNATE)[type]; }
        String nextHint() { return (alternate ? SPECIAL_HINT : ALTERNATE_HINT)[type]; }
        String summary() { return (alternate ? ALT_SUMMARY : TACTIC_SUMMARY)[type]; }
        float power() {
            float base=attackPower(type,level);
            if(!alternate) return base;
            return base*(type==0?1.5f:type==1?1.8f:type==CAMP?.5f:type==THUNDER?2:
                    type==BREEZE?1.4f:type==RESONANCE?1.85f:1f);
        }

        Tower(int type, float x, float y) {
            this.type = type;
            this.x = x;
            this.y = y;
            aimX = x + 24;
            aimY = y;
            spent = BUILD_COST[type];
        }
    }

    public static final class Enemy {
        public final int kind, id;
        final Road road;
        public final float maxHp;
        public float x, y, hp, progress, slow, age;
        public float hit;
        float marked,markLife=3,bound;
        int burns;
        float burnTime,burnPower,gustRest,rooted,thornTime,muted;
        float ritual=2.15f;
        void mark(float duration) {
            if(duration>=marked)markLife=marked=duration;
        }
        float bindingTime() { return kind==3?1.2f:2.6f; }
        boolean hastened, sheltered;
        int wards;
        float healing=1.8f, shieldFlash;
        public int facing = 1;
        private float pin, speed, recoil;
        private final float lane;
        private float passing;
        private int segment = 1;

        Enemy(int kind, int id, float health, float speed, Stage stage) {
            this(kind,id,health,speed,stage.roads[0]);
        }
        Enemy(int kind,int id,float health,float speed,Road road) {
            this.road=road;
            this.kind = kind;
            this.id = id;
            maxHp = health;
            hp = health;
            this.speed = speed;
            lane=kind==3?0:((id-1)%3-1)*9.5f;
            passing=lane;
            x = road.path[0][0];
            y = road.path[0][1];
        }
        float toGate() { return road.pathLength-progress; }
        void damage(float value) {
            if(wards>0) {
                wards--; shieldFlash=.24f;
                if(muted<=0)return;
            }
            if(sheltered)value*=.73f;
            if(marked>0)value*=1.3f;
            hp-=value;
            hit=1;
        }
    }

    public static final class Effect {
        static final int BUILD=10, RAISE=38, CROWN=39, SWITCH=40;
        boolean site() { return type==BUILD || type==RAISE || type==CROWN || type==SWITCH; }
        static final int ALTERNATE=21;
        static final int AID=24;
        static final int FALCON=28,BRAND=29,BASH=30,PULSE=31;
        static final int SPARK=32, LINK=33, THUNDERBOLT=34;
        static final int SPILL=35, STORES=36, SUMMON=37;
        static final int FIREBIRD=41, GUST=42, MIRROR=43, ROOT=44, BEAT=45, SCORCH=46, THORN=47;
        static final int DEW=48, BLOOM=49, MEND=50, WISP=51, HUSH=52;
        static final int BELL=53, SKIP=54, WARD=55;
        Signal spirit;
        int soundType() { return type>=ALTERNATE && type<=ALTERNATE+2 ? type-ALTERNATE : type; }
        public final int type;
        public final float x, y, maxLife;
        public float toX,toY;
        public float life;
        // Visual tracking ends on contact. Damage, gold and targeting stay on the simulation tick.
        private Enemy subject;
        boolean enhanced;
        Enemy fallen;
        float impactDelay;
        private final float contact;
        float flightTime() { return contact; }
        private float travelDuration() {
            if(type==DEW || type==WISP)return .142f;
            if(type>=FIREBIRD && type<=BEAT)return type==MIRROR?.069f:.135f;
            if(type==SCORCH || type==THORN)return 0;
            if(type==SPARK || type==THUNDERBOLT)return .063f;
            if(type==LINK)return maxLife-.26f;
            if(type==FALCON || type==BRAND)return .235f;
            if(type==BASH)return .082f;
            if(type==AID+3)return maxLife*.39f;
            if(type==1 || type==ALTERNATE+1)return .165f;
            if(type==16 || type==6 || type==0 || type==2 || type>=ALTERNATE && type<=ALTERNATE+2)
                return Math.min(.133f,.062f+distance(x,y,toX,toY)*.00043f);
            return maxLife*.56f;
        }
        Effect follow(Enemy target) { subject=target; return this; }
        boolean ground() { return type==AID+1 || type==AID+2 || type==PULSE; }
        float fallProgress() { return (maxLife-life-impactDelay)/(fallen.kind==3?.24f:.16f); }
        void advance(float delta) {
            life-=delta;
            if(subject!=null) {
                toX=subject.x; toY=subject.y;
                if(maxLife-life>=flightTime() || subject.hp<=0 || subject.toGate()<=0)subject=null;
            }
        }

        Effect(int type, float x, float y, float toX, float toY, float duration) {
            this.type = type;
            this.x = x;
            this.y = y;
            this.toX = toX;
            this.toY = toY;
            maxLife = duration;
            life = duration;
            contact = Math.min(duration*.9f,travelDuration());
        }
    }

    public static final class Guard {
        public float rallyX, rallyY;
        final Tower home;
        final int file;
        public float x,y,life=17,age,flash;
        public int facing=-1, opponent;
        private float reload;
        Guard(float x,float y,float rallyX,float rallyY) {
            this(x,y,rallyX,rallyY,null,0);
        }
        private Guard(float x,float y,float rallyX,float rallyY,Tower camp,int file) {
            this.x=x; this.y=y; this.rallyX=rallyX; this.rallyY=rallyY;
            home=camp; this.file=file;
            if(camp!=null)life=maxLife();
        }
        public boolean marching() { return Math.abs(x-rallyX)+Math.abs(y-rallyY)>1; }
        float maxLife() { return home==null?17:8+home.level*2; }
    }

    /** An ally walking the same surveyed road as the invaders. Cargo can be lost, never gate health. */
    static final class Wagon {
        private final Road road;
        private int segment;
        float x,y,progress,exposed;
        int facing,cargo,delivered;
        boolean following,protectedNow,arrived,threatened;
        Wagon(Road road) { this.road=road; reset(); }
        void reset() {
            segment=1; facing=1; cargo=CARGO_PER_WAVE; exposed=0;
            protectedNow=threatened=arrived=false;
            progress=road.pathLength*.19f;
            place();
        }
        private void place() {
            while(segment<road.path.length-1 && progress>road.ends[segment])segment++;
            int j=segment;
            float[] a=road.path[j-1],z=road.path[j];
            float t=(progress-road.ends[j-1])/(road.ends[j]-road.ends[j-1]);
            x=a[0]+t*(z[0]-a[0]);
            y=a[1]+t*(z[1]-a[1]);
            if(Math.abs(z[0]-a[0])>.8f)facing=z[0]>=a[0]?1:-1;
        }
        boolean covered(Battle b) {
            if(distance(x,y,b.hero.x,b.hero.y)<=ESCORT_RADIUS)return true;
            for(int i=0;i<b.guards.size();i++) {
                Guard g=b.guards.get(i);
                if(g.life>0 && distance(x,y,g.x,g.y)<=ESCORT_RADIUS)return true;
            }
            return false;
        }
        // Keep the banner and the three bales readable on both sides of a switchback.
        // A turn of the ox must not send the rider running straight through the cart.
        private static final int DIRECTIONS=32;
        private static final float[] arcX=new float[DIRECTIONS],arcY=new float[DIRECTIONS];
        static {
            for(int j=0;j<DIRECTIONS;j++) {
                double a=(j-2)*Math.PI*2/DIRECTIONS;
                arcX[j]=-(float)Math.cos(a); arcY[j]=-(float)Math.sin(a);
            }
        }
        void direct(Battle b) {
            Hero h=b.hero;
            float dx=h.targetX-x,dy=h.targetY-y;
            float best=Float.MAX_VALUE;
            boolean beside=dx*dx+dy*dy<90*90;
            // Prefer the near wheel. If a building blocks that side, slide around it.
            // Stay within melee reach even for the shortest-range commander.
            for(int radius=58;radius<=68;radius+=10) {
                for(int j=0;j<DIRECTIONS;j++) {
                    float px=radius*arcX[j],py=radius*arcY[j];
                    float loss=(px+54)*(px+54)+(py-22)*(py-22);
                    if(beside)loss+=1.8f*((px-dx)*(px-dx)+(py-dy)*(py-dy));
                    if(loss>=best || x+px<12 || x+px>948 || y+py<12 || y+py>468 ||
                            !b.openPost(h,x+px,y+py))continue;
                    best=loss; h.targetX=x+px; h.targetY=y+py;
                    if(best<2)return;
                }
            }
        }
        void move(Battle b) {
            if(arrived)return;
            progress+=STEP*37;
            if(progress>=road.pathLength-22) {arrive(b);return;}
            place();
            if(following)direct(b);
            protectedNow=covered(b);
            threatened=false;
            if(cargo==0)return;
            if(!protectedNow)for(int i=0;i<b.enemies.size();i++) {
                Enemy e=b.enemies.get(i);
                if(e.hp>0 && e.toGate()>0 && within(x,y,e,62)) { threatened=true; break; }
            }
            exposed=threatened?exposed+STEP:Math.max(0,exposed-2*STEP);
            if(exposed>=1.15f) {
                cargo--; exposed=0;
                b.effects.add(new Effect(Effect.SPILL,x,y,x,y,.72f));
            }
        }
        void arrive(Battle b) {
            if(arrived)return;
            delivered+=cargo; b.grant(cargo*CARGO_VALUE);
            arrived=true; threatened=false;
            float[] gate=road.path[road.path.length-1];
            if(cargo>0)b.effects.add(new Effect(Effect.STORES,gate[0]-38,gate[1],gate[0]-38,gate[1],.87f));
        }
    }
    final Wagon wagon;
    boolean toggleEscort() {
        if(wagon==null || !playing() || wagon.arrived)return false;
        wagon.following=!wagon.following;
        if(wagon.following)wagon.direct(this);
        else { hero.targetX=hero.x; hero.targetY=hero.y; }
        return true;
    }
    public final int stageIndex, heroType, totalWaves, maxLives;
    public final boolean showdown;
    public final Mode mode;
    final Aid aid;
    final Lord lord;
    boolean aidUsed;
    float aidTime;
    public final Stage stage;
    public final Tower[] towers;
    // A single patch per site keeps overlapping brambles from multiplying with attack speed.
    static final class Briars {
        final Tower home;
        final float x,y,radius,power;
        float life;
        Briars(Tower tower,Enemy target) {
            home=tower; x=target.x; y=target.y;
            radius=briarRadius(tower.level); life=tower.level==MAX_LEVEL?3:1.6f;
            power=attackPower(BRIAR,tower.level)*.32f;
        }
    }
    static float briarRadius(int tier) { return tier==3?62:tier==2?47:40; }
    final List<Briars> patches=new ArrayList<>(8);
    public final List<Enemy> enemies = new ArrayList<>(48);
    public final List<Effect> effects = new ArrayList<>(48);
    public final List<Guard> guards = new ArrayList<>(26);
    private final float[] campRoad=new float[4];
    private final Enemy[] chained=new Enemy[MAX_LEVEL+1];
    private Enemy focus;
    public boolean guardsCalled;
    public Phase phase = Phase.PREP;
    public int wave, gold, kills, lives;
    // Monotonic only for this live field. A restored checkpoint starts with no pending reward.
    private int gained;
    int gainedGrain() { return gained; }
    private void grant(int amount) { gained+=amount; gold+=amount; }
    int breachKind=-1,breachRoad=-1;
    public static final class Hero {
        public final int type;
        public float x,y,targetX,targetY,flash;
        public int facing=-1;
        int hits;
        float distance;
        private float reload;
        Hero(int type){this.type=type;}
        void post(float x,float y) {this.x=targetX=x; this.y=targetY=y;}
        boolean moving() {return Math.abs(x-targetX)>1 || Math.abs(y-targetY)>1;}
    }
    public final Hero hero,ally;
    public float skillCooldown,time;
    float drumTime;
    private float spawnDelay,accumulator;
    private int spawned, waveSize, unitSequence;

    public Battle(int stageIndex) {
        this(stageIndex, 0);
    }

    public Battle(int stageIndex, int heroType) {
        this(stageIndex,heroType,false);
    }

    public Battle(int stageIndex, int heroType, boolean showdown) {
        this(stageIndex,heroType,showdown?Mode.SHOWDOWN:Mode.CAMPAIGN);
    }
    /** Detached practice formation. Uses the normal fourth hit, effects, physics, and status timers.
     * The caller never puts this scene in an active mission or a save slot. */
    static Battle demonstration(int type) {
        Battle drill=new Battle(0,type);
        drill.phase=Phase.WAVE;
        drill.wave=type==FALCON?drill.totalWaves:1;
        drill.waveSize=drill.spawned=3;
        boolean close=HERO_REACH[type]<90;
        drill.hero.post(close?105:type==DRUMMER?97:73,105);
        drill.hero.facing=1;
        drill.hero.hits=3;
        drill.hero.reload=.46f;
        if(type==DRUMMER)drill.towers[0]=new Tower(0,44,89);
        if(type==LOTUS) {
            Guard friend=new Guard(107,134,107,134);
            friend.life=4;
            drill.guards.add(friend);
        }
        for(int i=0;i<3;i++) {
            float y=i==0?107:i==1?78:132;
            float base=close?148:type==DRUMMER?166:185;
            float x=base+(i==1?26:i==2?32:0);
            Road line=new Road(new float[][]{{320,y},{0,y}});
            Enemy unit=new Enemy(type==FALCON && i==1?3:type==LANTERN && i==0?VANGUARD:i==2?2:0,
                    2+3*i,160,close?11:18,line);
            unit.x=x;unit.y=y;unit.facing=-1;unit.progress=320-x;
            drill.enemies.add(unit);
        }
        return drill;
    }
    static int defaultAlly(int lead) { return lead==0 || lead==DRUMMER || lead==WARDEN?1:0; }
    /** An isolated rehearsal with durable targets. Never registered as an active checkpoint. */
    static Battle practice(int type,int variant) {
        Battle b=new Battle(0);
        b.phase=Phase.WAVE; b.wave=1; b.waveSize=b.spawned=3;
        b.hero.post(916,427);
        Tower t=b.towers[0]=new Tower(type,55,112);
        t.level=variant==0?1:MAX_LEVEL;
        t.alternate=variant==2; t.reload=.35f;
        if(type==CAMP) {
            t.aimX=130; t.aimY=113;
            for(int i=0;i<t.level;i++)
                b.guards.add(new Guard(59,109,135,113+(i==0?0:i==1?-22:22),t,i));
        } else if(type==RESONANCE) {
            b.towers[1]=new Tower(0,108,74);
            b.towers[1].reload=.58f;
        }
        for(int i=0;i<3;i++) {
            float y=i==0?114:i==1?93:135;
            float x=(type==CAMP?157:170)+(i==0?0:i==1?21:31);
            Road road=new Road(new float[][]{{246,y},{0,y}});
            Enemy unit=new Enemy(i==1?1:i==2?2:0,i*3+2,350,16,road);
            unit.x=x;unit.y=y;unit.progress=246-x;unit.facing=-1;
            b.enemies.add(unit);
        }
        return b;
    }
    public Battle(int stageIndex, int heroType, Mode mode) {
        this(stageIndex,heroType,mode,mode.paired()?defaultAlly(heroType):-1);
    }
    Battle(int stageIndex,int heroType,Mode mode,int companion) {
        if (stageIndex < 0 || stageIndex >= STAGES.length) {
            throw new IllegalArgumentException("Unknown stage: " + stageIndex);
        }
        if (heroType < 0 || heroType >= HERO_NAMES.length) {
            throw new IllegalArgumentException("Unknown commander: " + heroType);
        }
        if(mode.paired()?(companion<0 || companion>=HERO_NAMES.length || companion==heroType):companion!=-1)
            throw new IllegalArgumentException("Invalid ally for this mission");
        hero=new Hero(heroType);
        ally=mode.paired()?new Hero(companion):null;
        this.stageIndex = stageIndex;
        this.heroType = heroType;
        this.mode=mode;
        showdown=mode==Mode.SHOWDOWN;
        aid=localAid(stageIndex);
        lord=mode==Mode.SIEGE?LORDS[stageIndex]:null;
        stage=map(mapIndex());
        totalWaves=stage.waves;
        maxLives=lives=showdown?1:mode==Mode.SIEGE?3:mode==Mode.CONVOY?4:mode.paired()?5:12;
        towers=new Tower[stage.pads.length];
        gold=mode==Mode.CONVOY?179+stageIndex*12:mode==Mode.NIGHT?220+stageIndex*16:
                showdown?SORTIE_STORES[stageIndex]:mode==Mode.SIEGE?280+30*stageIndex:mode.paired()?216+18*stageIndex:125+10*stageIndex;
        wagon=mode==Mode.CONVOY?new Wagon(stage.roads[0]):null;
        float[] gate=stage.path[stage.path.length-1];
        int approach=stage.path.length-2;
        while(approach>0 && stage.pathLength-stage.roads[0].ends[approach]<115) approach--;
        float[] post=stage.path[approach];
        hero.post(post[0],post[1]+(gate[1]>post[1]?-12:14));
        if(ally!=null) {
            // Keep the eight pads exposed and start on opposite approaches.
            if(mode==Mode.SIEGE) {
                switch(stageIndex) {
                    case 0:hero.post(322,269); ally.post(603,330); break;
                    case 1:hero.post(353,230); ally.post(593,313); break;
                    case 2:hero.post(370,266); ally.post(576,232); break;
                    default:hero.post(352,227); ally.post(610,293); break;
                }
                ally.facing=1;
            } else if(mode==Mode.NIGHT) {
                hero.post(426,183); ally.post(525,324);
                if(stageIndex==0) { hero.post(387,222); ally.post(499,356); }
                if(stageIndex==1) { hero.post(377,176); ally.post(501,359); }
                if(stageIndex==2) { hero.post(436,221); ally.post(514,350); }
            } else switch(stageIndex) {
                case 0:hero.post(770,176); ally.post(754,357); break;
                case 1:hero.post(767,208); ally.post(765,312); break;
                case 2:hero.post(739,158); ally.post(776,351); break;
                default:hero.post(777,200); ally.post(777,360); break;
            }
        }
    }

    private boolean playing() {
        return phase == Phase.PREP || phase == Phase.WAVE;
    }

    private boolean validPad(int pad) {
        return pad >= 0 && pad < towers.length;
    }

    public static float range(int type, int level) {
        if (type < 0 || type >= RANGE.length || level < 1 || level > MAX_LEVEL) return 0;
        return RANGE[type] + (level - 1) * 12f;
    }

    static float attackPower(int type,int level) {
        return DAMAGE[type] * (1 + 0.64f * (level - 1));
    }

    boolean canAffordSite() {
        if(!playing())return false;
        for(int slot=0;slot<QUICK_COUNT;slot++)if(gold>=BUILD_COST[shortcuts.get(slot)])return true;
        return false;
    }
    boolean upgradeReady(int pad) {
        int cost=upgradeCost(pad);
        return playing() && cost>=0 && gold>=cost;
    }
    // A second order replaces the previous badge on this site only, even on a paused clock.
    private void clearSiteEffects(Tower tower) {
        for(int i=effects.size()-1;i>=0;i--) {
            Effect e=effects.get(i);
            if(e.site() && e.x==tower.x && e.y==tower.y)effects.remove(i);
        }
    }
    private void siteEffect(Tower tower,int action,float duration) {
        clearSiteEffects(tower);
        effects.add(new Effect(action,tower.x,tower.y,tower.x,tower.y,duration));
    }

    public boolean build(int pad, int type) {
        if (!playing() || !validPad(pad) || towers[pad] != null) return false;
        if (type < 0 || type >= BUILD_COST.length || gold < BUILD_COST[type]) return false;
        Tower tower = new Tower(type, stage.pads[pad][0], stage.pads[pad][1]);
        if(type==CAMP && !assign(tower,tower.x,tower.y))return false;
        towers[pad] = tower;
        if(mode==Mode.CAMPAIGN && phase==Phase.WAVE)deployed|=1<<pad;
        // Placing a new structure directly under an officer leaves them standing beside it.
        makeRoom(hero,tower);
        if(ally!=null)makeRoom(ally,tower);
        gold -= tower.spent;
        siteEffect(tower,Effect.BUILD,.54f);
        return true;
    }

    /** Returns -1 for an empty, missing or fully upgraded pad. */
    public int upgradeCost(int pad) {
        if (!validPad(pad) || towers[pad] == null || towers[pad].level == MAX_LEVEL) return -1;
        Tower tower = towers[pad];
        return tower.level == 1 ? BUILD_COST[tower.type] + 12 : BUILD_COST[tower.type] * 2 + 4;
    }

    public boolean upgrade(int pad) {
        int cost = upgradeCost(pad);
        if (!playing() || cost < 0 || gold < cost) return false;
        Tower tower = towers[pad];
        gold -= cost;
        tower.spent += cost;
        tower.level++;
        if(tower.type==CAMP) {
            for(Guard g:guards) if(g.home==tower) g.life+=2;
            formUp(tower);
        }
        siteEffect(tower,tower.level==MAX_LEVEL?Effect.CROWN:Effect.RAISE,.76f);
        return true;
    }

    public boolean togglePriority(int pad) {
        if (!playing() || !validPad(pad) || towers[pad] == null || towers[pad].type==CAMP) return false;
        Tower tower = towers[pad];
        tower.eliteFirst = !tower.eliteFirst;
        return true;
    }

    /** A free stance change must not reset reloads, heal guards or reroll targets. */
    boolean switchTactic(int pad) {
        if(!playing() || !validPad(pad))return false;
        Tower tower=towers[pad];
        if(tower==null || tower.level!=MAX_LEVEL)return false;
        tower.alternate=!tower.alternate;
        if(tower.type==BRIAR)clearPatch(tower);
        siteEffect(tower,Effect.SWITCH,.56f);
        return true;
    }

    public int sellValue(int pad) {
        if(!validPad(pad) || towers[pad]==null)return 0;
        int paid=towers[pad].spent;
        return canRearrange()?paid:paid*7/10;
    }
    boolean canRearrange() { return phase==Phase.PREP && wave==0; }

    boolean emptyOpening() { return canRearrange() && occupied()==0; }
    // A rehearsal always happens on a separate preparation state. Committing it is a single
    // replacement, never a series of purchases that might stop halfway on the live board.
    static final int[] OPENING_PADS={1,3,4,5,6};
    Battle opening(Lineup plan) {
        if(!emptyOpening() || plan==null)return null;
        Battle staged=restore(checkpoint());
        if(staged==null)return null;
        staged.equip(signal);
        staged.shortcuts(plan);
        for(int i=0;i<(mode==Mode.CAMPAIGN?2:QUICK_COUNT);i++) {
            if(!staged.build(OPENING_PADS[i],plan.get(i)))break;
        }
        return staged.occupied()==0?null:staged;
    }

    public boolean sell(int pad) {
        int refund = sellValue(pad);
        if (!playing() || refund <= 0) return false;
        gold += refund;
        clearSiteEffects(towers[pad]);
        if(towers[pad].type==BRIAR)clearPatch(towers[pad]);
        for(int i=guards.size()-1;i>=0;i--)if(guards.get(i).home==towers[pad])guards.remove(i);
        towers[pad] = null;
        return true;
    }

    public boolean orderHero(float x,float y) { return orderHero(hero,x,y); }
    boolean orderHero(Hero recipient,float x,float y) {
        if(!playing() || recipient==null || (recipient!=hero && recipient!=ally) || !onField(x,y))return false;
        if(wagon!=null)wagon.following=false;
        resolvePost(recipient,x,y,post);
        recipient.targetX=post[0];
        recipient.targetY=post[1];
        return true;
    }

    private final float[] post=new float[2];
    static final float GATE_CENTER_LIMIT=911;
    private void makeRoom(Hero officer,Tower tower) {
        if(crowds(officer.targetX,officer.targetY,tower.x,tower.y-5,41,40))
            if(wagon!=null && wagon.following)wagon.direct(this);
            else orderHero(officer,officer.targetX,officer.targetY);
    }
    private static boolean crowds(float x,float y,float cx,float cy,float rx,float ry) {
        float dx=(x-cx)/rx,dy=(y-cy)/ry;
        return dx*dx+dy*dy<1;
    }
    private boolean openPost(Hero officer,float x,float y) {
        for(Tower t:towers)if(t!=null && crowds(x,y,t.x,t.y-5,41,40))return false;
        Hero other=officer==hero?ally:hero;
        if(other!=null && crowds(x,y,other.targetX,other.targetY,34,34))return false;
        float[] gate=stage.path[stage.path.length-1];
        return !crowds(x,y,Math.min(gate[0],GATE_CENTER_LIMIT),gate[1]-10,51,44);
    }
    // Preview and commit use the same nearest free footprint. Never snap a clear order to a road.
    void resolvePost(Hero officer,float x,float y,float[] result) {
        result[0]=x=Math.max(12,Math.min(948,x));
        result[1]=y=Math.max(12,Math.min(468,y));
        if(openPost(officer,x,y))return;
        // Prefer a clear approach on the same side as the gesture. Check at most 224 candidates.
        for(int radius=5;radius<=70;radius+=5) {
            for(int n=0;n<16;n++) {
                double angle=(n+4)*Math.PI/8;
                float px=x+(float)Math.cos(angle)*radius,py=y+(float)Math.sin(angle)*radius;
                if(px<12 || px>948 || py<12 || py>468 || !openPost(officer,px,py))continue;
                result[0]=px;
                result[1]=py;
                return;
            }
        }
    }

    static boolean onField(float x, float y) {
        return x >= 0 && x <= 960 && y >= 0 && y <= 480;
    }

    boolean moveCamp(int pad,float x,float y) {
        if(!playing() || !validPad(pad) || !onField(x,y)) return false;
        Tower t=towers[pad];
        if(t==null || t.type!=CAMP || !assign(t,x,y))return false;
        effects.add(new Effect(9,t.x,t.y,t.aimX,t.aimY,.64f));
        return true;
    }
    static boolean reaches(Tower t,float x,float y) {
        return distance(x,y,t.x,t.y)<=range(CAMP,t.level)+.01f;
    }
    private boolean assign(Tower t,float x,float y) {
        stage.nearestRoad(x,y,campRoad);
        if(!reaches(t,campRoad[0],campRoad[1]))return false;
        t.aimX=campRoad[0]; t.aimY=campRoad[1]; formUp(t);
        return true;
    }
    private void formUp(Tower t) {
        stage.nearestRoad(t.aimX,t.aimY,campRoad);
        for(Guard g:guards) if(g.home==t) {
            float side=t.detachment()==1?0:g.file==2?0:(g.file==0?-1:1)*(t.detachment()==3?15:10);
            g.rallyX=t.aimX+side*campRoad[2]; g.rallyY=t.aimY+side*campRoad[3];
            g.opponent=0;
        }
    }
    private void deploy(Tower t) {
        int slots=0;
        for(Guard g:guards) if(g.home==t)slots|=1<<g.file;
        boolean changed=false;
        for(int file=0;file<t.detachment();file++) {
            if((slots&(1<<file))!=0)continue;
            guards.add(new Guard(t.x,t.y,t.aimX,t.aimY,t,file));
            changed=true;
        }
        if(changed) { formUp(t); t.flash=1; }
    }
    public boolean rally(float x,float y) {
        if(phase!=Phase.WAVE || guardsCalled || !onField(x,y)) return false;
        float[] rally=new float[4];
        stage.nearestRoad(x,y,rally);
        float fromX=hero.x,fromY=hero.y;
        float nearest=distance(fromX,fromY,rally[0],rally[1]);
        if(ally!=null) {
            float d=distance(ally.x,ally.y,rally[0],rally[1]);
            if(d<nearest) { nearest=d; fromX=ally.x; fromY=ally.y; }
        }
        for(Tower tower:towers) {
            if(tower==null) continue;
            float d=distance(tower.x,tower.y,rally[0],rally[1]);
            if(d<nearest){nearest=d; fromX=tower.x; fromY=tower.y;}
        }
        guardsCalled=true;
        effects.add(new Effect(9,fromX,fromY,rally[0],rally[1],.64f));
        for(int side=-1;side<=1;side+=2)
            guards.add(new Guard(fromX+3*side,fromY+4,rally[0]+9*side*rally[2],rally[1]+9*side*rally[3]));
        return true;
    }

    private boolean signalReadyAt(float x, float y) {
        return phase == Phase.WAVE && skillCooldown <= 0 && onField(x, y);
    }

    boolean signalCanHit(float x, float y, Enemy enemy) {
        return enemy.hp > 0 && enemy.toGate()>0 && within(x, y, enemy, signal.radius);
    }

    /** Live, side-effect-free target count for the touch reticle at this instant. */
    public int signalTargets(float x, float y) {
        if (!signalReadyAt(x, y)) return 0;
        int count = 0;
        for (Enemy enemy : enemies) if (signalCanHit(x, y, enemy)) count++;
        return count;
    }

    public boolean cast(float x, float y) {
        if (!signalReadyAt(x, y)) return false;
        boolean hit = false;
        for (Enemy enemy : enemies) {
            if (!signalCanHit(x, y, enemy)) continue;
            enemy.damage((49 + waveStrength() * 3)*signal.power);
            switch(signal) {
                case BEACON:
                    enemy.pin=Math.max(enemy.pin,enemy.kind==3?.3f:.9f);
                    effects.add(new Effect(11,x,y,enemy.x,enemy.y,.52f));
                    break;
                case BIRD:
                    effects.add(new Effect(11,x,y,enemy.x,enemy.y,.60f));
                    break;
                case TIGER:
                    enemy.mark(4);
                    break;
                case DRAGON:
                    enemy.recoil=Math.max(enemy.recoil,Math.min(enemy.progress,enemy.kind==3?38:112));
                    break;
                case TORTOISE:
                    enemy.bound=enemy.bindingTime();
                    enemy.pin=Math.max(enemy.pin,enemy.bound);
                    break;
            }
            hit = true;
        }
        if (!hit) return false;
        if(signal==Signal.BEACON)effects.add(new Effect(4, x, y, x, y, 0.69f));
        else {
            Effect spirit=new Effect(Effect.SUMMON,x,y,x,y,.96f);
            spirit.spirit=signal;
            effects.add(spirit);
        }
        skillCooldown = SKILL_COOLDOWN;
        settleEnemies();
        settleWave();
        return true;
    }

    boolean aidReady() {
        if(phase!=Phase.WAVE || aidUsed)return false;
        for(int i=0;i<enemies.size();i++) {
            Enemy enemy=enemies.get(i);
            if(enemy.hp>0 && enemy.toGate()>0 && (aid!=Aid.TIDE || enemy.progress>0))return true;
        }
        return false;
    }

    /** A brief opportunity, never an automatic use of the player's support order. */
    boolean counterWindow(Enemy chief) {
        if(lord==null || phase!=Phase.WAVE || aidUsed || chief==null || chief.kind!=3 ||
                chief.hp<=0 || chief.muted>0 || chief.toGate()<=0)return false;
        switch(lord) {
            case SUN:
                // The horn speeds up the actual volley, so wait until a defender can reach him.
                if(chief.wards==0)return false;
                if(eligible(chief,hero.x,hero.y,HERO_REACH[hero.type]) ||
                        eligible(chief,ally.x,ally.y,HERO_REACH[ally.type]))return true;
                for(Tower t:towers)if(t!=null && t.type!=CAMP && eligible(chief,t.x,t.y,range(t.type,t.level)))return true;
                return false;
            case TIGER:
                return charging(chief) || chief.age%3.6f>2 && chief.slow<3.6f-chief.age%3.6f;
            case WATER:
                if(chief.healing>1.85f || chief.progress<=0)return false;
                for(Enemy e:enemies)
                    if(e!=chief && e.hp<e.maxHp && eligible(e,chief.x,chief.y,HEAL_RANGE))return true;
                return false;
            case BOAR:
                return chief.hp>FIRE_POWER && chief.hp-FIRE_POWER<=chief.maxHp*.5f;
            default:return false;
        }
    }
    private static final int FIRE_POWER=48;

    /** Never charge a local order in a gap between groups. All routes use their own distance. */
    boolean callAid() {
        if(!aidReady())return false;
        aidUsed=true;
        switch(aid) {
            case HORN:
                aidTime=3;
                for(Tower t:towers) if(t!=null && t.type!=CAMP) aidEffect(t.x,t.y,.75f);
                aidEffect(hero.x,hero.y,.75f);
                if(ally!=null)aidEffect(ally.x,ally.y,.75f);
                break;
            case WIND:
                aidTime=4;
                for(Enemy e:enemies) if(e.hp>0 && e.toGate()>0) {
                    e.slow=Math.max(e.slow,aidTime);
                    sweepEffect(e,.76f);
                }
                break;
            case TIDE:
                for(Enemy e:enemies) if(e.hp>0 && e.toGate()>0 && e.progress>0) {
                    e.recoil=Math.max(e.recoil,Math.min(e.progress,e.kind==3?36:78));
                    if(e.kind==3 && lord==Lord.WATER)e.healing=HEAL_PERIOD;
                    sweepEffect(e,.71f);
                }
                break;
            case FIRE:
                Enemy previous=null,before=null;
                for(int hit=0;hit<3;hit++) {
                    Enemy target=null;
                    for(Enemy e:enemies) {
                        if(e==previous || e==before || e.hp<=0 || e.toGate()<=0)continue;
                        if(target==null || preferFire(e,target))target=e;
                    }
                    if(target==null) break;
                    before=previous; previous=target;
                    target.damage(FIRE_POWER);
                    if(target.kind==3 && lord==Lord.BOAR && target.hp<=target.maxHp*.5f)
                        target.pin=Math.max(target.pin,2.5f);
                    effects.add(new Effect(Effect.AID+aid.ordinal(),target.x,target.y,target.x,target.y,
                            .50f+hit*.06f).follow(target));
                }
                settleEnemies(); settleWave();
                break;
        }
        return true;
    }
    private static boolean preferFire(Enemy a,Enemy b) {
        if((a.kind==3)!=(b.kind==3))return a.kind==3;
        return a.hp!=b.hp?a.hp>b.hp:a.toGate()<b.toGate();
    }
    private void sweepEffect(Enemy e,float duration) {
        // One painted gust per group. Every soldier still receives the full effect.
        for(int i=effects.size()-1;i>=0;i--) {
            Effect last=effects.get(i);
            if(last.type!=Effect.AID+aid.ordinal())break;
            if(within(last.x,last.y,e,58))return;
        }
        aidEffect(e.x,e.y,duration);
    }
    private void aidEffect(float x,float y,float duration) {
        effects.add(new Effect(Effect.AID+aid.ordinal(),x,y,x,y,duration));
    }

    public boolean startWave() {
        if (phase != Phase.PREP || wave >= totalWaves) return false;
        if(mode==Mode.CAMPAIGN)deployed|=occupied();
        wave++;
        spawned = 0;
        guardsCalled=false;
        aidUsed=false; aidTime=0;
        waveSize = countFor(wave);
        spawnDelay = 0;
        phase = Phase.WAVE;
        hero.hits=0; if(ally!=null)ally.hits=0; drumTime=0;
        for(Tower t:towers) if(t!=null && t.type==CAMP) {
            t.reload=0; deploy(t);
        }
        return true;
    }

    String approach(int road) {
        if(mode==Mode.SIEGE)return road==0?"서쪽":"동쪽";
        return road==0?"윗길":"아랫길";
    }
    private String[] queues(int number) {
        return (mode==Mode.SIEGE?SIEGES:mode==Mode.NIGHT?NIGHTFALL:RAIDS)[stageIndex][number-1];
    }
    private int countFor(int number) {
        if(mode.paired()) {
            String[] queues=queues(number);
            return queues[0].length()+queues[1].length();
        }
        if(mode==Mode.CONVOY)return CONVOYS[stageIndex][number-1].length();
        if (showdown) return SORTIES[stageIndex].length();
        return CAMPAIGNS[stageIndex][number-1].length();
    }

    private int waveStrength() { return waveStrength(wave); }
    private int waveStrength(int number) {
        if(mode==Mode.SIEGE)return STAGES[stageIndex].waves+number-1;
        return mode==Mode.CAMPAIGN?number:STAGES[stageIndex].waves-totalWaves+number;
    }

    static Stage map(int index) {
        if(index<STAGES.length)return STAGES[index];
        if(index<STAGES.length+PASSES.length)return PASSES[index-STAGES.length];
        int front=index%STAGES.length;
        switch(index/STAGES.length) {
            case 2:return PINCERS[front];
            case 3:return RINGS[front];
            case 4:return CARAVANS[front];
            case 5:return WATCHES[front];
            default:throw new IllegalArgumentException("Unknown battlefield: "+index);
        }
    }
    int mapIndex() { return stageIndex+mode.ordinal()*STAGES.length; }

    public Enemy boss() {
        if (phase == Phase.WAVE && wave == totalWaves)
            for (Enemy e : enemies) if (e.kind == 3 && e.hp>0 && e.toGate()>0) return e;
        return null;
    }

    /** The order is the same as the troop ids in the authored queues. */
    public int[] nextWaveRoster() {
        int[] roster = new int[TROOP_TYPES];
        if (phase != Phase.PREP) return roster;
        int nextWave = wave + 1;
        int size = countFor(nextWave);
        for (int i = 0; i < size; i++) roster[kindFor(nextWave, i)]++;
        return roster;
    }
    int nextRoadCount(int lane) {
        if(phase!=Phase.PREP || lane<0 || lane>=stage.roads.length) return 0;
        return mode.paired()?queues(wave+1)[lane].length():countFor(wave+1);
    }
    /** Use the spawn order for scouting so subgroups on unequal roads stay accurate. */
    int nextRoadKind(int lane,int kind) {
        if(phase!=Phase.PREP || lane<0 || lane>=stage.roads.length || kind<0 || kind>=TROOP_TYPES)return 0;
        int total=0, number=wave+1, size=countFor(number);
        for(int i=0;i<size;i++) if(roadFor(number,i)==lane && kindFor(number,i)==kind)total++;
        return total;
    }
    int nextBossRoad() {
        if(phase!=Phase.PREP || wave+1!=totalWaves) return -1;
        return mode.paired() && queues(wave+1)[1].indexOf('3')>=0 ? 1 : 0;
    }
    /** A first encounter in this campaign, or the final commander in any mission.
     * Read the same formations as the spawner so a resumed game needs no extra flags. */
    int briefingKind() {
        if(phase!=Phase.PREP)return -1;
        if(nextBossRoad()>=0)return 3;
        if(mode!=Mode.CAMPAIGN)return -1;
        String[] columns=CAMPAIGNS[stageIndex];
        for(int kind=ADEPT;kind>=1;kind--) {
            if(kind==3)continue;
            char code=(char)('0'+kind);
            if(columns[wave].indexOf(code)<0)continue;
            int previous=0;
            while(previous<wave && columns[previous].indexOf(code)<0)previous++;
            if(previous==wave)return kind;
        }
        return -1;
    }
    private int roadFor(int number,int ordinal) {
        if(!mode.paired()) return 0;
        String[] pair=queues(number);
        int common=Math.min(pair[0].length(),pair[1].length());
        if(ordinal<2*common)return ordinal%2;
        return pair[0].length()>pair[1].length()?0:1;
    }

    public int remaining() {
        if (phase == Phase.PREP) return countFor(wave + 1);
        return phase == Phase.WAVE ? waveSize - spawned + enemies.size() : 0;
    }

    /** Frontmost living attacker in the final 225 units of road, before it crosses the gate. */
    public Enemy gateThreat() {
        if (phase != Phase.WAVE) return null;
        Enemy front = null;
        for (Enemy enemy : enemies) {
            if (enemy.hp > 0 && enemy.toGate()<=225 && enemy.toGate()>0
                    && (front == null || enemy.toGate()<front.toGate())) {
                front = enemy;
            }
        }
        return front;
    }

    public int stars() {
        if (phase != Phase.WON || mode!=Mode.CAMPAIGN) return 0;
        return lives >= 10 ? 3 : lives >= 6 ? 2 : 1;
    }
    int gateDamage() {
        return lives*3<=maxLives?2:lives*3<=2*maxLives?1:0;
    }

    private static final String[] ENEMY_NAMES={"보병","기병","중장병","대장"};
    String enemyName(int kind) {
        return kind==ADEPT?ADEPTS[stageIndex]:kind==BEAST?BEASTS[stageIndex]:
                kind==VANGUARD?SPECIALISTS[stageIndex]:ENEMY_NAMES[kind];
    }
    String counter(int kind) {
        if(kind==ADEPT)return ADEPT_COUNTER[stageIndex];
        if(kind==BEAST)return BEAST_COUNTER[stageIndex];
        if(kind==VANGUARD) {
            if(stageIndex==0)return "창병으로 저지";
            if(stageIndex==1)return slowCounter();
            if(stageIndex==2)return "정예 우선으로 조준";
            return shortcuts.slot(0)>=0?"활루로 방패 제거":"연타로 방패 제거";
        }
        if(kind==2 || kind==3 && stageIndex==0 && lord==null) {
            if(shortcuts.slot(1)>=0)return "투석대로 공략";
            if(shortcuts.slot(EMBER)>=0)return "불새단으로 화상";
            if(shortcuts.slot(THUNDER)>=0)return "뇌전탑으로 공략";
            return "장수로 집중 공격";
        }
        if(kind==1)return slowCounter();
        return shortcuts.slot(0)>=0?"활루로 공략":"창병으로 저지";
    }
    private String slowCounter() {
        if(shortcuts.slot(2)>=0)return "쇠사슬대로 감속";
        if(shortcuts.slot(BRIAR)>=0)return "가시목으로 감속";
        if(shortcuts.slot(BREEZE)>=0)return "바람루로 밀기";
        return stageIndex==1?"돌풍으로 감속":"창병으로 저지";
    }
    String scoutTip(int kind) {
        String trait;
        if(kind==ADEPT)trait=ADEPT_TRAITS[stageIndex];
        else if(kind==BEAST)trait=BEAST_TRAITS[stageIndex];
        else if(kind==VANGUARD)trait=VANGUARD_TRAITS[stageIndex];
        else if(kind==2)trait=mode==Mode.SIEGE?"포위전에서는 화살 피해가 절반입니다.":"중장병은 화살에 강합니다.";
        else if(kind==1)trait="달릴 때는 투석 피해가 절반입니다.";
        else trait="보병은 무리지어 밀려옵니다.";
        return trait+"\n"+counter(kind);
    }
    String lastBreach() {
        if(breachKind<0 || breachKind>=TROOP_TYPES) return "";
        String road=mode.paired() && breachRoad>=0 && breachRoad<stage.roads.length?approach(breachRoad)+" · ":"";
        return road+(breachKind==3?stage.bossName:enemyName(breachKind));
    }
    boolean cargoLost() {return phase==Phase.LOST && lives>0 && wagon!=null && wagon.delivered==0;}
    public String defenseTip() {
        if(cargoLost())return "공세 전에 수레를 눌러 장수와 동행하세요. 한 짐은 지켜야 합니다.";
        if (breachKind>=VANGUARD || breachKind==1 || breachKind==2)
            return scoutTip(breachKind).replace("\n","  ·  ");
        if (breachKind==3) return stageIndex==0 && lord==null?"방패 대장은 화살에 강합니다.  ·  "+counter(3):stage.bossHint;
        return "진지 사거리 안에 창병을 보내 길목을 막으세요.";
    }

    /** A preparation checkpoint. A live wave can always be replayed from its last preparation. */
    public String checkpoint() {
        return checkpointFor(heroType,ally==null?-1:ally.type);
    }

    /** A swap keeps each post's orders and equipment in place. */
    Battle withCommander(int commander) {
        return withCommanders(commander,ally==null?-1:commander==ally.type?heroType:ally.type);
    }
    Battle withCommanders(int commander,int second) {
        if(!canRearrange() || commander<0 || commander>=HERO_NAMES.length)return null;
        if(ally==null?second!=-1:second<0 || second>=HERO_NAMES.length || second==commander)return null;
        Battle changed=restore(checkpointFor(commander,second));
        if(changed!=null)changed.equip(signal);
        return changed;
    }

    private String checkpointFor(int commander,int second) {
        if (phase != Phase.PREP) return null;
        // SP3 adds the second officer. Single-road saves without stances retain their old encoding.
        boolean recordPosts=mode==Mode.CAMPAIGN && wave>0;
        boolean tactics=recordPosts || ally!=null || mode==Mode.CONVOY;
        for(Tower t:towers)if(t!=null && t.alternate)tactics=true;
        StringBuilder data = new StringBuilder(recordPosts?"SG5":mode==Mode.SIEGE || mode.sideStory()?mode.code:ally!=null?"SP3":tactics?mode.tacticCode():mode.code);
        data.append('|').append(stageIndex).append('|').append(wave).append('|').append(lives)
            .append('|').append(gold).append('|').append(kills).append('|').append(hero.x).append('|').append(hero.y)
            .append('|').append(hero.targetX).append('|').append(hero.targetY).append('|').append(skillCooldown)
            .append('|').append(hero.reload).append('|').append(hero.facing).append('|').append(hero.flash)
            .append('|').append(time).append('|').append(accumulator);
        for (Tower tower : towers) {
            data.append('|');
            if (tower == null) {
                data.append('-');
            } else {
                data.append(tower.type).append(',').append(tower.level).append(',').append(tower.reload)
                    .append(',').append(tower.aimX).append(',').append(tower.aimY).append(',').append(tower.flash)
                    .append(',').append(tower.eliteFirst ? '1' : '0');
                if(tactics)data.append(',').append(tower.alternate?'1':'0');
            }
        }
        if(ally!=null)data.append('|').append(second).append(',').append(ally.x).append(',').append(ally.y)
                .append(',').append(ally.targetX).append(',').append(ally.targetY).append(',').append(ally.reload)
                .append(',').append(ally.facing).append(',').append(ally.flash);
        if(wagon!=null)data.append('|').append(wagon.delivered).append(',').append(wagon.following?1:0);
        if(recordPosts)data.append('|').append(deployed);
        data.append('|').append(commander);
        return data.toString();
    }

    /** Returns null for a corrupt or obsolete slot. No partial state escapes on failure. */
    public static Battle restore(String data) {
        if (data == null || data.length() > 1024) return null;
        boolean legacy = data.startsWith("SG1|");
        boolean recordPosts=data.startsWith("SG5|");
        boolean pair=data.startsWith("SP3|") || data.startsWith(Mode.SIEGE.code+"|") || data.startsWith(Mode.NIGHT.code+"|");
        Mode mode=pair?Mode.PINCER:Mode.CAMPAIGN;
        boolean tactics=pair || recordPosts;
        for(Mode candidate:Mode.values()) {
            if(data.startsWith(candidate.tacticCode()+"|")) {mode=candidate; tactics=true; break;}
            if(data.startsWith(candidate.code+"|")) {mode=candidate; break;}
        }
        boolean hasPriority=tactics || mode!=Mode.CAMPAIGN || data.startsWith("SG3|");
        if (!legacy && !data.startsWith("SG2|") && !hasPriority) return null;
        String[] fields = data.split("\\|", -1);
        if (fields.length < 17) return null;
        try {
            int stage = integer(fields[1], 0, STAGES.length - 1);
            if (fields.length != 16 + STAGES[stage].pads.length + (legacy ? 0 : pair || mode==Mode.CONVOY || recordPosts ? 2 : 1)) return null;
            int commander = legacy ? 0 : integer(fields[fields.length - 1], 0, HERO_NAMES.length - 1);
            String[] second=pair?fields[fields.length-2].split(",",-1):null;
            if(pair && second.length!=8)return null;
            Battle b=pair?new Battle(stage,commander,mode,integer(second[0],0,HERO_NAMES.length-1)):
                    new Battle(stage,commander,mode);
            if(pair) {
                b.ally.x=decimal(second[1],0,960); b.ally.y=decimal(second[2],0,480);
                b.ally.targetX=decimal(second[3],0,960); b.ally.targetY=decimal(second[4],0,480);
                b.ally.reload=decimal(second[5],0,reloadLimit(b.ally.type)); b.ally.facing=integer(second[6],-1,1);
                b.ally.flash=decimal(second[7],0,1);
                if(b.ally.facing==0)return null;
            }
            b.wave = integer(fields[2], 0, b.totalWaves - 1);
            if(mode==Mode.CAMPAIGN) {
                int all=(1<<b.towers.length)-1;
                if(recordPosts && b.wave==0)return null;
                // A legacy game already underway has no evidence of earlier sales.
                b.deployed=recordPosts?integer(fields[fields.length-2],0,all):b.wave==0?0:all;
            }
            b.lives = integer(fields[3], 1, b.maxLives);
            int available = b.gold;
            for (int w = 1; w <= b.wave; w++) {
                b.unitSequence += b.countFor(w);
                available += 16 + 2 * w;
            }
            b.kills = integer(fields[5], 0, b.unitSequence);
            // Bosses exist only in the terminal wave and cannot be present in a prep checkpoint.
            if (b.unitSequence - b.kills != b.maxLives - b.lives) return null;
            if(b.wagon!=null) {
                String[] cargo=fields[fields.length-2].split(",",-1);
                if(cargo.length!=2)return null;
                b.wagon.delivered=integer(cargo[0],0,b.wave*CARGO_PER_WAVE);
                b.wagon.following=integer(cargo[1],0,1)==1;
                available+=b.wagon.delivered*CARGO_VALUE;
            }
            available += b.kills * 7;
            b.gold = integer(fields[4], 0, available);
            b.hero.x = decimal(fields[6], 0, 960);
            b.hero.y = decimal(fields[7], 0, 480);
            b.hero.targetX = decimal(fields[8], 0, 960);
            b.hero.targetY = decimal(fields[9], 0, 480);
            b.skillCooldown = decimal(fields[10], 0, SKILL_COOLDOWN);
            b.hero.reload = decimal(fields[11], 0, reloadLimit(b.heroType));
            b.hero.facing = integer(fields[12], -1, 1);
            if (b.hero.facing == 0) return null;
            b.hero.flash = decimal(fields[13], 0, 1);
            b.time = decimal(fields[14], 0, Float.MAX_VALUE);
            b.accumulator = decimal(fields[15], -0.0000011f, STEP);
            int invested = 0;
            for (int i = 0; i < b.towers.length; i++) {
                if (fields[16 + i].equals("-")) continue;
                String[] slot = fields[16 + i].split(",", -1);
                if (slot.length != (tactics ? 8 : hasPriority ? 7 : 6)) return null;
                int type = integer(slot[0], 0, hasPriority ? TOWER_NAMES.length - 1 : CAMP-1);
                int level = integer(slot[1], 1, MAX_LEVEL);
                Tower tower = new Tower(type, b.stage.pads[i][0], b.stage.pads[i][1]);
                b.towers[i] = tower;
                while (tower.level < level) {
                    tower.spent += b.upgradeCost(i);
                    tower.level++;
                }
                invested += tower.spent;
                tower.reload = decimal(slot[2], 0, RELOAD[type]);
                tower.aimX = decimal(slot[3], 0, 960);
                tower.aimY = decimal(slot[4], 0, 480);
                tower.flash = decimal(slot[5], 0, 1);
                if (hasPriority) {
                    if (!slot[6].equals("0") && !slot[6].equals("1")) return null;
                    tower.eliteFirst = slot[6].equals("1");
                }
                if(tactics) {
                    if(!slot[7].equals("0") && !slot[7].equals("1"))return null;
                    tower.alternate=slot[7].equals("1");
                    if(tower.alternate && level!=MAX_LEVEL)return null;
                }
                if(type==CAMP) {
                    b.stage.nearestRoad(tower.aimX,tower.aimY,b.campRoad);
                    if(tower.eliteFirst || !reaches(tower,tower.aimX,tower.aimY)
                            || distance(tower.aimX,tower.aimY,b.campRoad[0],b.campRoad[1])>.05f)return null;
                }
            }
            return invested + b.gold <= available ? b : null;
        } catch (IllegalArgumentException invalidData) {
            return null;
        }
    }

    private static int integer(String text, int min, int max) {
        int value = Integer.parseInt(text);
        if (value < min || value > max) throw new IllegalArgumentException();
        return value;
    }

    private static float decimal(String text, float min, float max) {
        float value = Float.parseFloat(text);
        if (!(value >= min && value <= max)) throw new IllegalArgumentException();
        return value;
    }

    public void update(float dt) {
        if (!playing() || !(dt > 0) || Float.isInfinite(dt)) return;
        // Prevent a suspended device from silently playing an entire missed wave.
        accumulator += Math.min(dt, 0.5f);
        while (accumulator + 0.000001f >= STEP && playing()) {
            accumulator -= STEP;
            tick();
        }
    }

    // The last hit can finish playing while the outcome and the simulation clock are frozen.
    void advanceEffects(float dt) {
        if(dt<=0)return;
        for (int i = effects.size() - 1; i >= 0; i--) {
            Effect effect = effects.get(i);
            effect.advance(dt);
            if (effect.life <= 0) effects.remove(i);
        }
    }
    private void tick() {
        time += STEP;
        skillCooldown = Math.max(0, skillCooldown - STEP);
        drumTime=Math.max(0,drumTime-STEP);
        aidTime=Math.max(0,aidTime-STEP);
        advanceEffects(STEP);
        advanceHero(hero);
        if(ally!=null)advanceHero(ally);
        if (phase == Phase.WAVE) {
            spawnDelay -= STEP;
            if (spawned < waveSize && spawnDelay <= 0) spawnNext();
            advanceEnemies();
            if(!patches.isEmpty())advancePatches();
            advanceGuards();
            if(wagon!=null)wagon.move(this);
        }
        for (Tower tower : towers) {
            if (tower == null) continue;
            float pace=tower.type==CAMP?1:attackRate(tower.x,tower.y,tower);
            tower.stunned=Math.max(0,tower.stunned-STEP);
            tower.flash = Math.max(0, tower.flash - (tower.type==CAMP?2.8f:5f) * STEP);
            if(tower.stunned>0)continue;
            tower.reload = Math.max(0, tower.reload - STEP*pace*(tower.dim?.70f:1));
            if (phase == Phase.WAVE && tower.reload == 0) {
                if(tower.type==CAMP) deploy(tower); else shoot(tower);
            }
        }
        if (phase == Phase.WAVE) {
            strike(hero);
            if(ally!=null)strike(ally);
            settleEnemies();
            settleWave();
        }
    }

    private void advanceHero(Hero hero) {
        hero.flash=Math.max(0,hero.flash-3.2f*STEP);
        hero.reload=Math.max(0,hero.reload-STEP*(aid==Aid.HORN && aidTime>0?1.5f:1));
        float dx = hero.targetX - hero.x, dy = hero.targetY - hero.y;
        float d = (float) Math.sqrt(dx * dx + dy * dy);
        if (d < 0.01f) return;
        float f = Math.min(1, (hero.type == 1 ? 229f : 183f) * STEP / d);
        hero.distance+=d*f;
        hero.x += dx * f;
        hero.y += dy * f;
        if (Math.abs(dx) > 1) hero.facing = dx > 0 ? 1 : -1;
    }

    int firstAppearance(int kind,int from) {
        for(int n=from;n<=totalWaves;n++) {
            int size=countFor(n);
            for(int i=0;i<size;i++)if(kindFor(n,i)==kind)return n;
        }
        return -1;
    }
    static int bounty(int kind) {
        return kind==3?32:kind==2 || kind>=VANGUARD?7:5;
    }
    float health(int kind,int wave) {
        float hp = (35 + 7 * waveStrength(wave) + 5.5f * stageIndex) * (kind == 1 ? 0.72f : kind == 2 ? 1.55f : 1f);
        // The short mountain course already favours sprinting cavalry.
        if(mode==Mode.NIGHT)hp*=1.27f+.047f*wave;
        if(mode==Mode.CONVOY)hp*=1.23f+.085f*wave;
        if(mode==Mode.SIEGE)hp*=stageIndex==1?1.01f+.04f*wave:stageIndex==2?1.025f+.044f*wave:1.06f+.071f*wave;
        if (kind == 3)hp = lord==null?270+94*stageIndex:lord.health;
        if(kind==VANGUARD) {
            if(stageIndex==1) hp*=.78f;
            if(stageIndex==0) hp*=1.18f;
        }
        if(kind==ADEPT) {
            hp*=stageIndex==1?.81f:stageIndex==3?.90f:1;
        } else if(kind==BEAST) {
            hp*=stageIndex==1?.74f:stageIndex==2?1.04f:1;
        }
        if(mode==Mode.CAMPAIGN && stageIndex>0) {
            // Keep early formations approachable. Later columns can hold together
            // long enough for their healer or standard to affect the encounter.
            float ramp=(wave-1f)/(totalWaves-1);
            hp*=kind==3?1+.08f*stageIndex:1+.15f*stageIndex*(.35f+.65f*ramp);
        }
        return hp;
    }
    float speed(int kind) {
        if(kind==3)return stageIndex==1?51:35;
        if(kind==VANGUARD)return stageIndex==1?68:stageIndex==3?40:48;
        if(kind==ADEPT)return stageIndex==1?63:46;
        if(kind==BEAST)return stageIndex==0?56:stageIndex==1?72:stageIndex==2?41:49;
        return kind==1?77:kind==2?39:53;
    }
    private void spawnNext() {
        int kind=kindFor(wave, spawned);
        int route=roadFor(wave,spawned);
        Enemy unit=new Enemy(kind,++unitSequence,health(kind,wave),speed(kind),stage.roads[route]);
        if(kind==VANGUARD && stageIndex==3)unit.wards=2;
        if(kind==3 && lord==Lord.SUN)unit.wards=4;
        enemies.add(unit);
        spawned++;
        // Three files arrive as a group; the pause before the next one retains the wave's mean tempo.
        float interval=Math.max(.52f,1.12f-waveStrength()*.045f-stageIndex*.055f);
        if(mode==Mode.CAMPAIGN && stageIndex>0)interval*=.94f;
        if(mode.paired()) {
            // Launch the starts of paired files together, then continue the longer column alone.
            boolean paired=spawned<waveSize && route==0 && roadFor(wave,spawned)==1;
            spawnDelay=paired?.09f:interval*(spawned%6==0?1.94f:.78f);
        } else spawnDelay=interval*(spawned%3==0?2.18f:spawned%3==1?.38f:.44f);
    }

    private int kindFor(int waveNumber, int ordinal) {
        if(mode.paired()) {
            String[] pair=queues(waveNumber);
            int route=roadFor(waveNumber,ordinal);
            int common=Math.min(pair[0].length(),pair[1].length());
            int position=ordinal<2*common?ordinal/2:ordinal-common;
            return pair[route].charAt(position)-'0';
        }
        if(mode==Mode.CONVOY)return CONVOYS[stageIndex][waveNumber-1].charAt(ordinal)-'0';
        if (showdown) return SORTIES[stageIndex].charAt(ordinal)-'0';
        return CAMPAIGNS[stageIndex][waveNumber-1].charAt(ordinal)-'0';
    }

    boolean charging(Enemy e) {
        if(e.muted>0 || aid==Aid.WIND && aidTime>0)return false;
        if(e.kind==BEAST && e.pin<=0 && e.slow<=0) {
            if(stageIndex==0)return e.hp<=e.maxHp*.5f;
            if(stageIndex==3)return e.age>2.4f;
        }
        if(e.kind==VANGUARD && stageIndex==1)return e.pin<=0 && e.slow<=0 && e.age%3.6f<1.10f;
        if(e.kind==3 && lord!=null) {
            if(lord==Lord.TIGER)return e.pin<=0 && e.slow<=0 && e.age%3.6f<1.15f;
            return lord==Lord.BOAR && e.pin<=0 && e.hp<=e.maxHp*.5f;
        }
        return e.kind==3 && ((stageIndex==1 && e.age % 4.8f < 1.25f)
                || (stageIndex==3 && e.hp<e.maxHp*.5f));
    }
    // A rider overtaking a slower unit in its file leans out before they coincide.
    // Work in road distance: adjacent switchbacks and the other approach are independent.
    private float ridingLine(Enemy rider) {
        if(rider.kind!=1 || rider.pin>0)return rider.passing;
        float near=42;
        for(int i=0;i<enemies.size();i++) {
            Enemy ahead=enemies.get(i);
            if(ahead.road!=rider.road || ahead.kind==1 || ahead.hp<=0 ||
                    Math.abs(ahead.lane-rider.lane)>5)continue;
            near=Math.min(near,Math.abs(ahead.progress-rider.progress));
        }
        float side=rider.lane==0 ? (rider.id%2==0?14:-14) : rider.lane>0?-13:13;
        float aim=rider.lane+(side-rider.lane)*Math.min(1,(42-near)/23);
        rider.passing+=Math.max(-58*STEP,Math.min(58*STEP,aim-rider.passing));
        return rider.passing;
    }
    boolean standardRaised(Enemy unit) {
        return stageIndex==0 && unit.kind==VANGUARD && unit.muted<=0 && unit.pin<=0 && unit.hp>0 && unit.toGate()>0;
    }
    private void reinforceColumn() {
        if(stageIndex!=0 && stageIndex!=2)return;
        for(int i=0;i<enemies.size();i++) enemies.get(i).sheltered=false;
        for(int i=0;i<enemies.size();i++) {
            Enemy special=enemies.get(i);
            if(special.kind!=VANGUARD || special.hp<=0 || special.muted>0 || special.pin>0 || special.toGate()<=0)continue;
            if(stageIndex==2 && (special.healing-=STEP)>0) continue;
            Enemy patient=null;
            for(int j=0;j<enemies.size();j++) {
                Enemy other=enemies.get(j);
                if(other.kind>=3 || !eligible(other,special.x,special.y,AURA_RADIUS))continue;
                if(stageIndex==0)other.sheltered=true;
                else if(other.hp<other.maxHp && (patient==null || other.hp<patient.hp))patient=other;
            }
            if(patient!=null) {
                patient.hp=Math.min(patient.maxHp,patient.hp+17);
                special.healing=2.7f;
                effects.add(new Effect(20,special.x,special.y,patient.x,patient.y,.57f));
            }
        }
    }
    boolean boarStunned(Enemy e) {
        return lord==Lord.BOAR && e.kind==3 && e.hp<=e.maxHp*.5f && e.pin>0;
    }
    private void waterPulse(Enemy sage) {
        if(sage.muted>0 || sage.pin>0 || sage.recoil>0 || sage.toGate()<=0 || (sage.healing-=STEP)>0)return;
        sage.healing=HEAL_PERIOD;
        for(Enemy e:enemies) {
            if(e==sage || e.hp>=e.maxHp || !eligible(e,sage.x,sage.y,HEAL_RANGE))continue;
            e.hp=Math.min(e.maxHp,e.hp+14);
            effects.add(new Effect(20,sage.x,sage.y,e.x,e.y,.57f));
        }
    }
    boolean flying(Enemy e) {
        return e.kind==BEAST && stageIndex==1 && e.muted<=0 && e.slow<=0 && e.pin<=0 && e.recoil<=0;
    }
    boolean darkens(Enemy e) {
        return e.kind==ADEPT && stageIndex==3 && e.muted<=0 && e.pin<=0 && e.hp>0 && e.toGate()>0;
    }
    // No new arrivals are created here. Each additional figure has one visible, interruptible skill.
    private void invoke(Enemy e) {
        if(e.hp<=0 || e.toGate()<=0 || e.muted>0 || e.pin>0 || e.recoil>0)return;
        if(e.kind==BEAST) {
            if(stageIndex==2 && (e.ritual-=STEP)<=0) {
                e.ritual=3;
                if(e.wards==0)protect(e,e);
            }
            return;
        }
        if(stageIndex==3) {
            for(Tower t:towers)if(t!=null && t.type!=CAMP && within(t.x,t.y,e,DUSK_RANGE))t.dim=true;
            return;
        }
        if((e.ritual-=STEP)>0)return;
        if(stageIndex==0) {
            Tower nearest=null;
            float near=BELL_RANGE;
            for(Tower t:towers) {
                if(t==null || t.type==CAMP || t.stunned>0)continue;
                float d=distance(e.x,e.y,t.x,t.y);
                if(d<near) { nearest=t;near=d; }
            }
            if(nearest==null)return;
            nearest.stunned=.85f; e.ritual=3.7f;
            effects.add(new Effect(Effect.BELL,e.x,e.y,nearest.x,nearest.y,.54f));
        } else if(stageIndex==1) {
            if(e.slow>0)return;
            e.ritual=3.8f;
            if(e.toGate()<=66)return;
            e.progress+=45;
            effects.add(new Effect(Effect.SKIP,e.x,e.y,e.x,e.y,.36f));
        } else {
            Enemy friend=null;
            for(Enemy a:enemies) {
                if(a.kind>=3 || a.hp>=a.maxHp || a.wards>0 || !eligible(a,e.x,e.y,PEARL_RANGE))continue;
                if(friend==null || a.hp<friend.hp)friend=a;
            }
            if(friend!=null) {protect(e,friend);e.ritual=3.6f;}
        }
    }
    private void protect(Enemy source,Enemy target) {
        target.wards=1;
        effects.add(new Effect(Effect.WARD,source.x,source.y,target.x,target.y,.56f));
    }
    private void advanceEnemies() {
        Enemy drummer = null, healer=null;
        if(stageIndex==3)for(Tower t:towers)if(t!=null)t.dim=false;
        if(stageIndex==2 || lord==Lord.BOAR)for(Enemy e:enemies) {
            if(e.kind!=3 || e.muted>0 || e.hp<=0 || e.toGate()<=0)continue;
            if(lord==Lord.WATER)healer=e;
            else if(lord==null || charging(e))drummer=e;
        }
        for (Enemy enemy : enemies) {
            enemy.age += STEP;
            enemy.muted=Math.max(0,enemy.muted-STEP);
            enemy.gustRest=Math.max(0,enemy.gustRest-STEP);
            enemy.rooted=Math.max(0,enemy.rooted-STEP);
            if(enemy.burns>0 && enemy.hp>0 && (enemy.burnTime-=STEP)<=.00001f) {
                enemy.burnTime+=.4f;
                enemy.burns--;
                enemy.damage(enemy.burnPower);
                effects.add(new Effect(Effect.SCORCH,enemy.x,enemy.y,enemy.x,enemy.y,.28f));
                if(enemy.hp<=0)continue;
            }
            enemy.shieldFlash=Math.max(0,enemy.shieldFlash-STEP);
            enemy.marked=Math.max(0,enemy.marked-STEP);
            enemy.hit = Math.max(0,enemy.hit-6.4f*STEP);
            if(aid==Aid.WIND && aidTime>0)enemy.slow=Math.max(enemy.slow,aidTime);
            if(enemy.kind>=ADEPT)invoke(enemy);
            float pace = enemy.slow > 0 ? (enemy.kind == 3 ? 0.72f : 0.52f) : 1f;
            if (charging(enemy)) pace *= enemy.kind==BEAST && stageIndex==3?
                    1+Math.min(.65f,(enemy.age-2.4f)*.17f):stageIndex==1?1.58f:1.55f;
            enemy.hastened=drummer!=null && enemy!=drummer && within(drummer.x,drummer.y,enemy,ENEMY_DRUM_RADIUS);
            if (enemy.hastened) pace *= 1.25f;
            if(enemy.recoil>0) {
                float push=Math.min(enemy.recoil,STEP*148);
                enemy.progress=Math.max(0,enemy.progress-push);
                enemy.recoil-=push;
                while(enemy.segment>1 && enemy.progress<enemy.road.ends[enemy.segment-1])enemy.segment--;
            } else if (enemy.pin <= 0) enemy.progress += STEP * enemy.speed * pace;
            enemy.slow = Math.max(0, enemy.slow - STEP);
            enemy.pin = Math.max(0, enemy.pin - STEP);
            enemy.bound=Math.max(0,enemy.bound-STEP);
            Road road=enemy.road;
            while (enemy.segment < road.path.length - 1 && enemy.progress > road.ends[enemy.segment]) enemy.segment++;
            int s = enemy.segment;
            float t = Math.min(1, (enemy.progress - road.ends[s - 1]) / (road.ends[s] - road.ends[s - 1]));
            float[] a = road.path[s - 1], b = road.path[s];
            float lane=ridingLine(enemy)*Math.min(1,Math.min(enemy.progress,Math.max(0,enemy.toGate()))/18f);
            float nx=road.normalX[s-1]+(road.normalX[s]-road.normalX[s-1])*t;
            float ny=road.normalY[s-1]+(road.normalY[s]-road.normalY[s-1])*t;
            enemy.x=a[0]+(b[0]-a[0])*t+lane*nx;
            enemy.y=a[1]+(b[1]-a[1])*t+lane*ny;
            if (Math.abs(b[0] - a[0]) > 1) enemy.facing = b[0] >= a[0] ? 1 : -1;
        }
        if(healer!=null)waterPulse(healer);
        reinforceColumn();
    }

    Enemy priorityTarget(Tower tower) {
        if(phase!=Phase.WAVE || tower==null || tower.type==CAMP) return null;
        return selectTarget(tower.x,tower.y,range(tower.type,tower.level),tower.eliteFirst);
    }

    /** A temporary order, never serialized. Towers and officers out of reach keep firing normally. */
    Enemy focused() { return focus; }
    boolean designate(Enemy target) {
        if(phase!=Phase.WAVE || target==null || target.hp<=0 || target.toGate()<=0 ||
                !enemies.contains(target))return false;
        focus=target==focus?null:target;
        return true;
    }
    int inReach() {
        if(focus==null)return 0;
        int units=eligible(focus,hero.x,hero.y,HERO_REACH[hero.type])?1:0;
        if(ally!=null && eligible(focus,ally.x,ally.y,HERO_REACH[ally.type]))units++;
        for(Tower t:towers)
            if(t!=null && t.type!=CAMP && eligible(focus,t.x,t.y,range(t.type,t.level)))units++;
        return units;
    }

    private void shoot(Tower tower) {
        Enemy target = priorityTarget(tower);
        if (target == null) return;
        tower.reload = RELOAD[tower.type] * (1f - 0.07f * (tower.level - 1));
        tower.aimX = target.x;
        tower.aimY = target.y;
        tower.flash = 1;
        float power = tower.power();
        if(tower.type>=EMBER) {
            shrine(tower,target,power);
            return;
        }
        if(tower.type==THUNDER) {
            discharge(tower,target,power);
            return;
        }
        if(tower.alternate) {
            if(tower.type==0)arrowDamage(target,power);
            else if(tower.type==1) {
                if(target.kind==1 && target.slow<=0 && target.pin<=0)power*=.5f;
                target.damage(power);
            } else {
                target.damage(power);
                target.slow=Math.max(target.slow,1.35f);
                target.pin=Math.max(target.pin,target.kind==3?.18f:.64f);
            }
            effects.add(new Effect(Effect.ALTERNATE+tower.type,tower.x,tower.y,
                    target.x,target.y,tower.type==1?.46f:.34f).follow(target));
            return;
        }
        boolean special=tower.level==MAX_LEVEL;
        if (tower.type == 1) {
            float radius = 45 + tower.level * 3;
            for (Enemy enemy : enemies) {
                if (eligible(enemy,target.x,target.y,radius)) {
                    // Running cavalry can skirt the impact. Slows and roadblocks remove that advantage.
                    float impact=enemy==target?power:power*.66f;
                    if(enemy.kind==1 && enemy.slow<=0 && enemy.pin<=0) impact*=.5f;
                    enemy.damage(impact);
                    if(special) enemy.pin=Math.max(enemy.pin,enemy.kind==3?.12f:.4f);
                }
            }
            if(special) effects.add(new Effect(18,target.x,target.y,target.x,target.y,.60f));
        } else if (tower.type == 2) {
            target.damage(power);
            target.slow=Math.max(target.slow,1.8f+.3f*tower.level);
            if(special) {
                Enemy previous=target, other=null;
                for(int i=0;i<2;i++) {
                    Enemy next=null;
                    float nearest=82f;
                    for(Enemy candidate:enemies) {
                        if(candidate==target || candidate==other || !eligible(candidate,previous.x,previous.y,nearest))continue;
                        next=candidate;
                        nearest=distance(candidate.x,candidate.y,previous.x,previous.y);
                    }
                    if(next==null)break;
                    next.slow=Math.max(next.slow,1.7f);
                    next.damage(power*.5f);
                    effects.add(new Effect(19,previous.x,previous.y,next.x,next.y,.45f+i*.09f));
                    previous=other=next;
                }
            }
        } else {
            arrowDamage(target,power);
            if(special) {
                Enemy second=selectTarget(tower.x,tower.y,range(tower.type,tower.level),tower.eliteFirst,target);
                if(second!=null) {
                    arrowDamage(second,power);
                    effects.add(new Effect(0,tower.x+6,tower.y,second.x,second.y,.3f).follow(second));
                }
            }
        }
        Effect volley=new Effect(tower.type,tower.x,tower.y,target.x,target.y,tower.type==1?.42f:.26f).follow(target);
        volley.enhanced=special;
        effects.add(volley);
    }
    private void discharge(Tower tower,Enemy target,float power) {
        target.damage(power);
        int spark=tower.alternate?Effect.THUNDERBOLT:Effect.SPARK;
        effects.add(new Effect(spark,tower.x,tower.y-(tower.alternate?44:46+2*tower.level),
                target.x,target.y,.35f).follow(target));
        if(tower.alternate)return;
        // Jump to the other road first when it is in reach. A lone target cannot be hit twice.
        chained[0]=target;
        int count=1;
        while(count<=tower.level) {
            Enemy previous=chained[count-1],next=null;
            float best=Float.MAX_VALUE;
            search: for(int j=0;j<enemies.size();j++) {
                Enemy candidate=enemies.get(j);
                if(!eligible(candidate,previous.x,previous.y,ARC_REACH))continue;
                for(int k=0;k<count;k++)if(chained[k]==candidate) continue search;
                float score=distance(candidate.x,candidate.y,previous.x,previous.y);
                if(candidate.road==previous.road)score+=ARC_REACH+1;
                if(score<best) { best=score; next=candidate; }
            }
            if(next==null)break;
            power*=.76f;
            next.damage(power);
            effects.add(new Effect(Effect.LINK,previous.x,previous.y-13,
                    next.x,next.y,.323f+count*.05f).follow(next));
            chained[count++]=next;
        }
        for(int k=0;k<count;k++)chained[k]=null;
    }

    // The five ritual towers use the same aim order, economy, reload and upgrade system as the forts.
    // A hit absorbed by a ward cannot also apply the rider on that hit.
    private void shrine(Tower tower,Enemy target,float power) {
        int type=tower.type;
        boolean mastery=tower.level==MAX_LEVEL && !tower.alternate;
        int effect=Effect.FIREBIRD+type-EMBER;
        Effect hit=new Effect(effect,tower.x,tower.y-38,target.x,target.y,.46f).follow(target);
        hit.enhanced=tower.alternate;
        effects.add(hit);
        boolean ward=target.wards>0 && target.muted<=0;
        boolean eclipse=type==LUNAR && tower.alternate && target.marked>0;
        target.damage(eclipse?power*2:power);
        if(type==BRIAR) {
            clearPatch(tower);
            if(tower.alternate) {
                if(!ward && target.hp>0) {
                    target.rooted=target.kind==3?.4f:1.2f;
                    target.pin=Math.max(target.pin,target.rooted);
                }
            } else patches.add(new Briars(tower,target));
            return;
        }
        if(type==RESONANCE) {
            if(tower.alternate)for(int i=0;i<enemies.size();i++) {
                Enemy other=enemies.get(i);
                if(other!=target && eligible(other,target.x,target.y,68))other.damage(power*.72f);
            }
            return;
        }
        if(!ward && target.hp>0) {
            if(eclipse)target.marked=0;
            else applyBlessing(tower,target);
        }
        if(!mastery)return;
        // Two neighbours at most. Resolve ties in procession order, including along a second road.
        Enemy first=null,second=null;
        float near=73,far=73;
        for(int i=0;i<enemies.size();i++) {
            Enemy other=enemies.get(i);
            if(other==target || other.wards>0 && other.muted<=0 || !eligible(other,target.x,target.y,far))continue;
            float d=distance(other.x,other.y,target.x,target.y);
            if(d<near) { second=first; far=near; first=other; near=d; }
            else if(d<far) { second=other; far=d; }
        }
        if(first!=null)spread(tower,target,first,effect);
        if(second!=null)spread(tower,target,second,effect);
    }
    private void spread(Tower tower,Enemy from,Enemy to,int effect) {
        applyBlessing(tower,to);
        effects.add(new Effect(effect,from.x,from.y-14,to.x,to.y,.32f).follow(to));
    }
    private void applyBlessing(Tower tower,Enemy enemy) {
        if(tower.type==EMBER) {
            // Refresh without delaying the next tick, or letting a weak fire extend a stronger one.
            float power=tower.power()*(tower.alternate?.88f:.44f);
            if(enemy.burns==0)enemy.burnTime=.4f;
            else if(power<enemy.burnPower)return;
            enemy.burnPower=power; enemy.burns=3;
        } else if(tower.type==BREEZE) {
            if(enemy.gustRest>0 || enemy.progress<=1)return;
            float distance=tower.alternate?70:18+6*tower.level;
            if(enemy.kind==3)distance*=.32f;
            enemy.recoil=Math.max(enemy.recoil,Math.min(enemy.progress,distance));
            enemy.gustRest=tower.alternate?2.6f:1.45f;
        } else if(tower.type==LUNAR)enemy.mark(1.4f+.3f*tower.level);
    }
    private void clearPatch(Tower home) {
        for(int i=patches.size()-1;i>=0;i--)if(patches.get(i).home==home)patches.remove(i);
    }
    private void advancePatches() {
        for(int i=patches.size()-1;i>=0;i--)if((patches.get(i).life-=STEP)<=0)patches.remove(i);
        for(int i=0;i<enemies.size();i++) {
            Enemy enemy=enemies.get(i);
            Briars best=null;
            for(int j=0;j<patches.size();j++) {
                Briars patch=patches.get(j);
                if((best==null || patch.power>best.power) && eligible(enemy,patch.x,patch.y,patch.radius))
                    best=patch;
            }
            if(best==null) { enemy.thornTime=0; continue; }
            enemy.slow=Math.max(enemy.slow,.12f);
            if((enemy.thornTime+=STEP)>=.5f-.00001f) {
                enemy.thornTime-=.5f; enemy.damage(best.power);
                effects.add(new Effect(Effect.THORN,enemy.x,enemy.y,enemy.x,enemy.y,.26f));
            }
        }
    }
    private boolean resistsArrows(Enemy target) {
        return target.kind==2 || target.kind==3 && stageIndex==0 && lord==null && target.muted<=0;
    }
    private void arrowDamage(Enemy target,float power) {
        target.damage(resistsArrows(target)?power*(mode==Mode.SIEGE?.5f:.64f):power);
    }

    private void advanceGuards() {
        for(int i=guards.size()-1;i>=0;i--) {
            Guard g=guards.get(i);
            g.age+=STEP; g.flash=Math.max(0,g.flash-4*STEP);
            g.reload=Math.max(0,g.reload-STEP*attackRate(g.x,g.y));
            if(g.marching()) {
                float dx=g.rallyX-g.x,dy=g.rallyY-g.y;
                float t=Math.min(1,205*STEP/(float)Math.hypot(dx,dy));
                g.x+=dx*t; g.y+=dy*t;
                if(Math.abs(dx)>1) g.facing=dx>0?1:-1;
                continue;
            }
            Enemy target=null;
            for(Enemy e:enemies) {
                if(e.hp<=0 || e.toGate()<=0 || flying(e) || !within(g.x,g.y,e,30)) continue;
                if(e.kind!=3 && engaged(e.id,g))continue;
                if(e.id==g.opponent) { target=e; break; }
                if(target==null || e.toGate()<target.toGate()) target=e;
            }
            g.opponent=target==null?0:target.id;
            if(g.home==null)g.life-=STEP*(target==null?1:2.8f);
            else if(target!=null)g.life-=STEP*(target.kind==3?3.5f:target.kind==2?2.2f:1.7f)*(g.home.alternate?.5f:1);
            if(g.life<=0) {
                if(g.home!=null && g.home.reload==0)g.home.reload=RELOAD[CAMP]-(g.home.level-1);
                guards.remove(i); continue;
            }
            if(target==null) continue;
            g.facing=target.x>=g.x?1:-1;
            if(target.kind!=3) target.pin=Math.max(target.pin,STEP*2);
            if(g.reload==0) {
                target.damage(g.home==null?7:g.home.power());
                g.flash=1; g.reload=.85f;
                effects.add(new Effect(8,g.x,g.y,target.x,target.y,.19f));
            }
        }
    }

    private boolean engaged(int enemyId,Guard guard) {
        for(int i=0;i<guards.size();i++) {
            Guard g=guards.get(i);
            if(g!=guard && g.opponent==enemyId && !g.marching())return true;
        }
        return false;
    }
    Hero drummer() { return hero.type==DRUMMER?hero:ally!=null && ally.type==DRUMMER?ally:null; }
    boolean lit(float x,float y) {
        return mode==Mode.NIGHT && (distance(x,y,hero.x,hero.y)<=LAMP_RADIUS ||
                distance(x,y,ally.x,ally.y)<=LAMP_RADIUS);
    }
    float attackRate(float x,float y) {
        return attackRate(x,y,null);
    }
    private float attackRate(float x,float y,Tower self) {
        return (inspired(x,y)?1.42f:1)+(aid==Aid.HORN && aidTime>0?.5f:0)+(lit(x,y)?.55f:0)+
                rhythm(x,y,self)*.01f;
    }
    static int boost(int level) { return level*9+9; }
    int rhythm(float x,float y,Tower self) {
        int speed=0;
        for(Tower t:towers) {
            if(t==null || t==self || t.type!=RESONANCE || t.alternate)continue;
            float reach=range(RESONANCE,t.level),dx=t.x-x,dy=t.y-y;
            if(dx*dx+dy*dy<=reach*reach)speed=Math.max(speed,boost(t.level));
        }
        return speed;
    }
    boolean inspired(float x,float y) {
        Hero player=drummer();
        return drumTime>0 && player!=null && distance(x,y,player.x,player.y)<=DRUM_RADIUS;
    }
    private boolean eligible(Enemy e,float x,float y,float radius) {
        return e.hp>0 && e.toGate()>0 && within(x,y,e,radius);
    }
    private void volley(Hero hero,Enemy e,float power) {
        float armor=resistsArrows(e)?(mode==Mode.SIEGE?.5f:.65f):1;
        e.damage(power*armor);
        effects.add(new Effect(6,hero.x,hero.y,e.x,e.y,.27f).follow(e));
    }
    private void strike(Hero hero) {
        if (hero.reload > 0) return;
        float reach=HERO_REACH[hero.type];
        Enemy target = selectTarget(hero.x, hero.y, reach, hero.type==FALCON || hero.type==LANTERN);
        if (target == null) return;
        hero.facing = target.x >= hero.x ? 1 : -1;
        hero.flash = 1;
        hero.hits=(hero.hits+1)%4;
        boolean skill=hero.hits==0;
        hero.reload=HERO_RELOAD[hero.type];
        if (hero.type==1) {
            volley(hero,target,12);
            if(skill) {
                Enemy second=null,third=null;
                for(Enemy e:enemies) {
                    if(e==target || !eligible(e,hero.x,hero.y,reach))continue;
                    if(second==null || e.toGate()<second.toGate()) {third=second;second=e;}
                    else if(third==null || e.toGate()<third.toGate())third=e;
                }
                if(second!=null)volley(hero,second,11);
                if(third!=null)volley(hero,third,11);
                effects.add(new Effect(13,hero.x,hero.y,target.x,target.y,.44f));
            }
        } else if(hero.type==DRUMMER) {
            target.damage(9);
            for(Enemy e:enemies)
                if(e!=target && eligible(e,target.x,target.y,46)) e.damage(4);
            if(skill)drumTime=2;
            effects.add(new Effect(skill?15:14,hero.x,hero.y,target.x,target.y,skill?.64f:.37f));
        } else if(hero.type==FROST) {
            target.damage(11);
            target.slow=Math.max(target.slow,1.05f);
            effects.add(new Effect(16,hero.x,hero.y,target.x,target.y,.34f).follow(target));
            if(skill) {
                for(Enemy e:enemies) if(eligible(e,target.x,target.y,ICE_RADIUS)) {
                    e.damage(7);
                    e.slow=Math.max(e.slow,1.8f);
                    e.pin=Math.max(e.pin,e.kind==3?.11f:.52f);
                }
                effects.add(new Effect(17,hero.x,hero.y,target.x,target.y,.68f));
            }
        } else if(hero.type==FALCON) {
            target.damage(13);
            effects.add(new Effect(Effect.FALCON,hero.x,hero.y,target.x,target.y,.46f).follow(target));
            if(skill) {
                target.mark(3);
                effects.add(new Effect(Effect.BRAND,hero.x,hero.y,target.x,target.y,.55f).follow(target));
            }
        } else if(hero.type==LOTUS || hero.type==LANTERN) {
            boolean mend=hero.type==LOTUS;
            if(skill && !mend)target.muted=Math.max(target.muted,target.kind==3?1:2);
            target.damage(mend?12:14);
            effects.add(new Effect(mend?Effect.DEW:Effect.WISP,hero.x,hero.y,target.x,target.y,.39f).follow(target));
            if(!skill)return;
            float radius=mend?BLOSSOM_RADIUS:SILENCE_RADIUS;
            for(Enemy e:enemies)if(eligible(e,target.x,target.y,radius)) {
                if(e==target)continue;
                if(!mend)e.muted=Math.max(e.muted,e.kind==3?1:2);
                e.damage(mend?8:7);
            }
            if(mend)for(Guard g:guards) {
                if(g.life<=0 || g.life>=g.maxLife() || distance(hero.x,hero.y,g.x,g.y)>LOTUS_REACH)continue;
                g.life=Math.min(g.maxLife(),g.life+3);
                effects.add(new Effect(Effect.MEND,hero.x,hero.y,g.x,g.y,.65f));
            }
            effects.add(new Effect(mend?Effect.BLOOM:Effect.HUSH,hero.x,hero.y,target.x,target.y,.71f));
        } else if(hero.type==WARDEN) {
            target.damage(15);
            target.pin=Math.max(target.pin,target.kind==3?.095f:.32f);
            effects.add(new Effect(Effect.BASH,hero.x,hero.y,target.x,target.y,.31f).follow(target));
            if(skill) {
                for(Enemy e:enemies) if(eligible(e,hero.x,hero.y,PUSH_RADIUS)) {
                    if(e!=target)e.damage(8);
                    // Keep the stronger local tide if both orders land on the same frame.
                    e.recoil=Math.max(e.recoil,Math.min(e.progress,e.kind==3?11:42));
                }
                effects.add(new Effect(Effect.PULSE,hero.x,hero.y,target.x,target.y,.54f));
            }
        } else {
            target.damage(17);
            target.pin = Math.max(target.pin, target.kind == 3 ? 0.055f : 0.18f);
            effects.add(new Effect(3, hero.x, hero.y, target.x, target.y, 0.29f));
            if(skill) {
                for(Enemy e:enemies)if(e!=target && eligible(e,hero.x,hero.y,reach))e.damage(12);
                effects.add(new Effect(12,hero.x,hero.y,target.x,target.y,.43f));
            }
        }
    }

    private static int priority(int kind) {
        if(kind==3)return TROOP_TYPES;
        return kind==BEAST?3:kind;
    }
    private Enemy selectTarget(float x, float y, float range, boolean eliteFirst) {
        return selectTarget(x,y,range,eliteFirst,null);
    }
    private Enemy selectTarget(float x,float y,float range,boolean eliteFirst,Enemy excluded) {
        Enemy best = null;
        for (Enemy enemy : enemies) {
            if(enemy==excluded || !eligible(enemy,x,y,range))continue;
            if(enemy==focus)return enemy;
            if (best != null) {
                if (eliteFirst && enemy.kind != best.kind) {
                    if (priority(enemy.kind)<priority(best.kind)) continue;
                } else if (enemy.toGate()>=best.toGate()) {
                    continue;
                }
            }
            best = enemy;
        }
        return best;
    }

    private void settleEnemies() {
        for (int i = enemies.size() - 1; i >= 0; i--) {
            Enemy enemy = enemies.get(i);
            if(enemy==focus && (enemy.hp<=0 || enemy.toGate()<=0))focus=null;
            if (enemy.hp <= 0) {
                grant(bounty(enemy.kind));
                kills++;
                Effect dust=new Effect(7,enemy.x,enemy.y,enemy.x,enemy.y,enemy.kind==3?.60f:.43f);
                dust.fallen=enemy;
                for(int j=effects.size()-1;j>=0;j--) {
                    Effect shot=effects.get(j);
                    if(shot.subject==enemy && shot.type!=Effect.BRAND) {
                        dust.impactDelay=Math.max(0,shot.flightTime()-(shot.maxLife-shot.life));
                        break;
                    }
                }
                effects.add(dust);
                enemies.remove(i);
            } else if (enemy.toGate()<=0) {
                // Several units can cross within one tick. Keep the one that broke the gate.
                if(lives>0) {
                    breachKind=enemy.kind;
                    breachRoad=enemy.road==stage.roads[0]?0:1;
                }
                lives = Math.max(0, lives - (enemy.kind == 3 ? 5 : 1));
                effects.add(new Effect(5, enemy.x, enemy.y, enemy.x, enemy.y, 0.42f));
                enemies.remove(i);
            }
        }
    }

    private void settleWave() {
        if (lives <= 0) {
            phase = Phase.LOST;
        } else if (spawned == waveSize && enemies.isEmpty()) {
            if(wagon!=null)wagon.arrive(this);
            if (wave == totalWaves) {
                phase= wagon!=null && wagon.delivered==0?Phase.LOST:Phase.WON;
            } else {
                grant(16 + wave * 2);
                phase = Phase.PREP;
            }
        }
        if(phase!=Phase.WAVE) {
            focus=null;
            if(wagon!=null && phase==Phase.PREP) {
                wagon.reset();
                if(wagon.following)wagon.direct(this);
            }
            guards.clear(); guardsCalled=false; aidTime=0; aidUsed=false;
            for(Tower t:towers)if(t!=null) {t.stunned=0;t.dim=false;}
            patches.clear();
            hero.hits=0; if(ally!=null)ally.hits=0; drumTime=0;
        }
    }

    private static boolean within(float x, float y, Enemy enemy, float radius) {
        float dx = x - enemy.x, dy = y - enemy.y;
        return dx * dx + dy * dy <= radius * radius;
    }

    private static float distance(float x, float y, float toX, float toY) {
        float dx = toX - x, dy = toY - y;
        return (float) Math.sqrt(dx * dx + dy * dy);
    }
}
