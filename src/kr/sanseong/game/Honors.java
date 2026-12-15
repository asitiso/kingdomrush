package kr.sanseong.game;

import android.graphics.*;
import android.view.*;
import android.widget.*;
import static kr.sanseong.game.CommandScreen.*;

/** One fixed matrix so every open battle, best result, and saved defense is one tap from the map. */
final class Honors {
    private final CommandScreen s;
    private final boolean small,stories;
    private final int rail;
    private final int[] total=new int[Battle.Mode.values().length];
    private boolean fourth, inlineFactions;

    Honors(CommandScreen screen) {
        s=screen;stories=s.mode.sideStory();
        small=s.compact() || s.getResources().getConfiguration().fontScale>1.17f;
        rail=small?63:101;
        for(int i=0;i<Battle.STAGES.length;i++) {
            if(s.sideBest(i,Battle.Mode.CONVOY)>0)total[4]++;
            if(s.sideBest(i,Battle.Mode.NIGHT)>0)total[5]++;
            total[0]+=s.stars(i);
            if(s.conquered(i))total[1]++;
            if(s.defended(i)>0)total[2]++;
            if(s.encircled(i))fourth=true;
            if(s.siegeBest(i)>0)total[3]++;
        }
    }
    void show() {
        int h=s.heightDp(),w=s.widthDp(),pad=small?7:18;
        LinearLayout content=s.stack(false);
        int bottom=Math.max(small?3:10,Math.round(s.gestureBottom/s.getResources().getDisplayMetrics().density));
        int rows=stories?2:fourth?4:3;
        int inset=small?3:9;
        inlineFactions=h-bottom-inset<48*(rows+1)+24;
        if(inlineFactions)bottom=Math.max(3,Math.min(bottom,h-48*(rows+1)-inset-2));
        int columns=inlineFactions?0:Math.min(small?38:65,Math.max(24,h-48*(rows+1)-bottom-inset-2));
        boolean hints=h>=columns+48+rows*51+bottom+44;
        int available=h-bottom-(hints?35:0)-columns-48-(small?3:9);
        int height=Math.max(48,Math.min(84,available/rows));
        content.setGravity(Gravity.CENTER_VERTICAL);
        s.pad(content,pad,small?3:9,pad,bottom);
        LinearLayout top=row();
        Button back=s.button("‹ 지도",Art.IRON,()->s.go(Page.CAMPAIGN));
        back.setContentDescription("전역 지도로 돌아가기");
        s.pad(back,3,0,3,0); back.setTextSize(small?13:15);
        top.addView(back,s.lp(rail,48));
        s.gap(top,small?8:18);
        TextView title=s.label(stories?"외전 전공록":"전공록",small?17:25,GOLD,true);
        s.single(title);
        s.grow(top,title,1);
        int flipWidth=0;
        if(s.stars(0)>0) {
            flipWidth=small?56:84;
            Button flip=s.button(stories?"본편":"외전",Art.JADE,s::flipCampaign);
            s.pad(flip,1,0,1,0); flip.setTextSize(small?13:15);
            flip.setContentDescription(stories?"본편 전공록":"외전 전공록");
            top.addView(flip,s.lp(flipWidth,48));
        }
        boolean showStory=!stories && s.storyComplete();
        int scenes=stories?1:rows+(showStory?1:0);
        int slot=Math.min(small?124:166,Math.max(51,(Math.min(w,984)-2*pad-rail-flipWidth-(small?93:136))/scenes));
        for(Ending scene:Ending.values()) {
            if(scene==Ending.STANDARD && !showStory)continue;
            if(scene==Ending.STARS || (scene==Ending.HARVEST)!=stories || scene==Ending.SPRING && !fourth)continue;
            s.gap(top,small?3:6);
            boolean won=s.earned(scene);
            String quota=stories?"외전 "+s.sideCount()+"/8":scene==Ending.SPRING?"내성 "+total[3]+"/4":scene==Ending.MORNING?"인장 "+total[1]+"/4":
                    scene==Ending.NIGHT?"깃발 "+total[2]+"/4":"전체 "+(total[0]+total[1]+total[2])+"/20";
            String name=scene==Ending.STANDARD?"본편 결말":won?scene.button+" 보기":quota;
            if(s.dp(slot-10)<title.getPaint().measureText(name)*.8f)
                name=scene==Ending.STANDARD?"결말":won?scene.button:quota.replace(" ","");
            Button view=s.button(name,won?(scene==Ending.FEAST?Art.RED:Art.JADE):Art.IRON,()->s.finale(scene));
            view.setTextSize(small?13:15);
            s.pad(view,4,0,4,0);
            int badge=small?19:25;
            if(s.dp(slot-badge-18)>=view.getPaint().measureText(name)) {
                view.setCompoundDrawablesRelative(s.art.badge(won?scene.token:Art.LOCK,s.dp(badge)),null,null,null);
                view.setCompoundDrawablePadding(s.dp(3));
            }
            view.setContentDescription(scene.title+(won?" 엔딩 보기":" 잠김, "+quota));
            s.disabled(view,won);
            top.addView(view,s.lp(slot,48));
        }
        content.addView(top,s.lp(FULL,48));
        if(!inlineFactions)headings(content,columns);
        table(content,height,hints);
        int width=Math.min(w,984);
        if(available<rows*48) {
            ScrollView scroll=new ScrollView(s.host);
            scroll.addView(content);s.safe.addView(scroll,s.bounded(width,FULL,Gravity.CENTER));
        } else s.safe.addView(content,s.bounded(width,FULL,Gravity.CENTER));
    }
    private void headings(LinearLayout content,int columns) {
        LinearLayout headings=row();
        TextView lead=s.label("전선",13,MUTED,true);
        lead.setGravity(Gravity.CENTER);
        headings.addView(lead,s.lp(rail,FULL));
        for(int i=0;i<Battle.STAGES.length;i++) {
            LinearLayout front=row(); front.setGravity(Gravity.CENTER);
            s.gap(headings,small?3:8);
            final int index=i;
            View landmark=new View(s.host) {
                final Paint brush=new Paint(Paint.FILTER_BITMAP_FLAG|Paint.ANTI_ALIAS_FLAG);
                final Bitmap tiles=stories?s.art.posts(s.host):s.art.forts;
                final int w=tiles.getWidth()/2, h=tiles.getHeight()/2;
                final Rect area=new Rect(index%2*w,index/2*h,(index%2+1)*w,(index/2+1)*h);
                final Rect target=new Rect();
                @Override protected void onDraw(Canvas c) {
                    target.set(0,0,getWidth(),getHeight());
                    c.drawBitmap(tiles,area,target,brush);
                }
            };
            front.addView(landmark,s.lp(columns,columns-2));
            s.gap(front,3);
            TextView name=s.label(Battle.STAGES[i].faction,small?14:18,WHITE,true);
            front.addView(name,s.lp(WRAP,FULL));
            s.grow(headings,front,1);
        }
        content.addView(headings,s.lp(FULL,columns));
    }
    private void table(LinearLayout content,int height,boolean hints) {
        for(Battle.Mode kind:Battle.Mode.values()) {
            if(kind.sideStory()!=stories || kind==Battle.Mode.SIEGE && !fourth)continue;
            LinearLayout lane=row();
            LinearLayout label=s.stack(false);label.setGravity(Gravity.CENTER);
            TextView titleMode=s.label(kind.title,small?13:16,WHITE,true); titleMode.setGravity(Gravity.CENTER);
            label.addView(titleMode,s.lp(FULL,WRAP));
            TextView score=s.label(total[kind.ordinal()]+(kind==Battle.Mode.CAMPAIGN?"/12":"/4"),13,GOLD,true);
            score.setGravity(Gravity.CENTER);label.addView(score,s.lp(FULL,WRAP));
            lane.addView(label,s.lp(rail,FULL));
            for(int i=0;i<Battle.STAGES.length;i++) {
                s.gap(lane,small?3:8);
                s.grow(lane,battleCell(i,kind),1);
            }
            content.addView(lane,s.lp(FULL,height));
        }
        if(hints) {
            String message=s.allSieges() && s.allHonors()?"네 내성을 지키고 별과 인장, 수비 깃발을 모두 모았습니다.":
                    fourth && !s.allSieges()?"같은 전선의 인장과 깃발을 모으면 포위전이 열립니다. 내성 네 곳을 지키면 봄날이 찾아옵니다.":
                    s.allHonors()?"네 전선의 별과 인장, 수비 깃발을 모두 모았습니다.":
                    "인장 넷과 깃발 넷을 모으면 두 이야기가 열립니다. 별 열두 개까지 모으면 연회가 열립니다.";
            if(stories)message=s.sideComplete()?"여덟 길을 지켰습니다. 달맞이 잔치에 초대합니다.":
                    "본편 전역마다 호송전과 야습전이 열립니다. 외전 여덟 곳을 지키면 달맞이 잔치가 열립니다.";
            TextView hint=s.label(message,13,MUTED,false);
            hint.setGravity(Gravity.CENTER);
            content.addView(hint,s.lp(FULL,35));
        }
    }
    private LinearLayout row() {
        LinearLayout line=s.stack(true); line.setGravity(Gravity.CENTER_VERTICAL); return line;
    }
    private Button battleCell(int i,Battle.Mode kind) {
        if(stories) {
            boolean convoy=kind==Battle.Mode.CONVOY,open=s.playable(i,kind);
            int best=s.sideBest(i,kind);
            boolean saved=open && s.inProgress(i,kind);
            String progress=best+(convoy?"/9짐":"/5");
            String label=!open?"잠김":saved?best>0?progress+" · 계속":"이어하기":best>0?progress:"도전";
            Button side=s.button(label,saved?Art.PAPER:!open?Art.IRON:best>0?Art.JADE:Art.RED,()->{
                s.selectFront(i,kind);s.go(Page.CAMPAIGN);
            });
            s.pad(side,small?3:9,0,small?3:9,0);
            side.setTextSize(small?13:16);
            int width=s.dp((Math.min(984,s.widthDp())-rail-(small?26:68))/4-(small?6:18));
            if(saved && side.getPaint().measureText(label)>width)side.setText("이어하기");
            else if(side.getPaint().measureText(label)+s.dp(33)<=width) {
                side.setCompoundDrawablePadding(s.dp(3));
                side.setCompoundDrawablesRelative(s.art.badge(open?convoy?Art.BALE:Art.MOON:Art.LOCK,s.dp(25)),null,null,null);
            }
            side.setContentDescription(Battle.STAGES[i].faction+" "+kind.title+", "+(!open?"전역 승리 필요":
                    (best>0?"최고 "+progress:"미완료")+(saved?", 이어하기":" 선택")));
            s.disabled(side,open); return side;
        }
        boolean normal=kind==Battle.Mode.CAMPAIGN,sealed=kind==Battle.Mode.SHOWDOWN;
        boolean ring=kind==Battle.Mode.SIEGE;
        String max=ring?"/3":"/5";
        int stars=s.stars(i),lives=ring?s.siegeBest(i):s.defended(i);
        boolean available=s.playable(i,kind);
        boolean done=normal?stars>0:sealed?s.conquered(i):lives>0;
        boolean saved=available && s.inProgress(i,kind);
        String score=normal?"별 "+stars+"개"+(s.guardian(i)?", "+Battle.GUARDIANS[i]+" 문장 획득":""):sealed?"인장 획득":"성문 "+lives+max;
        String best=normal?stars+"/3":sealed?"완료":lives+max;
        String label=!available?(ring && stars>0?s.conquered(i)?"깃발 필요":s.defended(i)>0?"인장 필요":"잠김":"잠김"):saved?(done?(normal?"별 ":sealed?"":"성문 ")+best+"\n이어하기":"이어하기"):
                !done?"도전":normal?"":best;
        Button b=s.button(label,saved?Art.PAPER:done?Art.JADE:available?Art.RED:Art.IRON,()->{
            s.selectFront(i,kind); s.go(Page.CAMPAIGN);
        });
        b.setTextSize(small?13:16); s.pad(b,9,0,9,0);
        if(saved && done) {
            String compactBest=normal?"별 "+stars:sealed?"인장":"성문 "+lives;
            String resume=compactBest+" · 계속";
            float width=s.dp((Math.min(984,s.widthDp())-rail-(small?26:68))/4-18);
            if(b.getPaint().measureText(resume)<=width)b.setText(resume);
        }
        b.setContentDescription(Battle.STAGES[i].faction+" "+kind.title+", "+
                (!available?(ring?"잠김, 결전과 협공 필요":"잠김"):(done?score:"미완료")+(saved?", 이어하기":" 선택")));
        int icon=s.dp(small?22:31);
        if(inlineFactions && normal) {
            String faction=Battle.STAGES[i].faction;
            b.setText(faction+(saved?" · 계속":!available?" · 잠김":!done?" · 출정":""));
            s.pad(b,6,0,6,0);
            if(done) {
                b.setCompoundDrawablePadding(s.dp(3));
                if(saved) {
                    String summary=faction+" "+stars+"/3 · 계속";
                    int width=s.dp((Math.min(984,s.widthDp())-rail-26)/4-14);
                    if(b.getPaint().measureText(summary)<=width)b.setText(summary);
                }
                else b.setCompoundDrawablesRelative(null,null,s.art.awards(stars,s.dp(16)),null);
            }
        } else if(available && !saved && done && normal) {
            // Center the three stars independently of padding and text scaling.
            b.setText(null);
            b.addOnLayoutChangeListener((v,l,t,r,bot,ol,ot,or,ob)->{
                if(r-l==or-ol)return;
                int side=Math.min(icon,(r-l-s.dp(14))/3);
                int inset=Math.max(0,(r-l-side*3)/2);
                b.setPaddingRelative(inset,0,inset,0);
                b.setCompoundDrawablesRelative(s.art.awards(stars,side),null,null,null);
            });
        } else if(!available || done && !saved) {
            int token=!available?Art.LOCK:sealed?Art.SEAL:ring?Art.INNER_SEAL:Art.FLAG;
            if(b.getPaint().measureText(label)+icon<=s.dp((Math.min(984,s.widthDp())-rail-(small?26:68))/4-18))
                b.setCompoundDrawablesRelative(s.art.badge(token,icon),null,null,null);
        }
        s.disabled(b,available);
        return b;
    }
}
