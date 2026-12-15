package kr.sanseong.game;

import android.graphics.*;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import static kr.sanseong.game.CommandScreen.*;

/** Responsive landscape menus. Only detail text scrolls; navigation and primary actions stay anchored. */
final class Menus {
    final CommandScreen s;
    Menus(CommandScreen screen) { s=screen; }

    private LinearLayout column() { return s.stack(false); }
    private LinearLayout row() { return s.stack(true); }
    private TextView line(LinearLayout parent,String value,float size,int ink,boolean bold) {
        TextView t=s.label(value,size,ink,bold); parent.addView(t,s.lp(FULL,WRAP)); return t;
    }
    private LinearLayout screenStack() {
        LinearLayout col=column();
        int side=s.widthDp()>850?32:s.compact()?12:20, v=s.compact()?6:12;
        s.pad(col,side,v,side,v);
        s.safe.addView(col,new FrameLayout.LayoutParams(FULL,FULL)); return col;
    }
    private void buttonRow(LinearLayout row,Button b,float weight) { s.grow(row,b,weight); }
    private ScrollView scroll(LinearLayout content) {
        ScrollView v=new ScrollView(s.host);
        v.setFillViewport(false);
        v.setVerticalScrollBarEnabled(true); v.setClipToPadding(false); v.addView(content);
        return v;
    }
    private void header(LinearLayout parent,String heading,String trailing,Runnable back) {
        LinearLayout h=row(); h.setGravity(Gravity.CENTER_VERTICAL);
        boolean indexBack=s.page==Page.GUIDE && s.guidePage>=0;
        Button b=s.button(indexBack?"‹  목록":"‹  뒤로",Art.IRON,back);
        b.setContentDescription(indexBack?"지휘 안내 목록":"이전 화면"); h.addView(b,s.lp(74,48)); s.gap(h,12);
        TextView name=s.label(heading,s.compact()?21:25,WHITE,true); s.single(name); s.grow(h,name,1);
        if(s.page==Page.GUIDE && s.guidePage<0) {
            Button book=s.button("적 도감",Art.JADE,()->s.browseEnemy(Battle.ADEPT));
            book.setContentDescription("적 도감, 네 전선의 병종과 대응법");
            h.addView(book,s.lp(105,48));
        } else if(s.widthDp()>510) {
            TextView meta=s.label(trailing,13,GOLD,true); meta.setGravity(Gravity.CENTER_VERTICAL|Gravity.END);
            h.addView(meta,s.lp(WRAP,FULL));
        }
        parent.addView(h,s.lp(FULL,48)); s.gap(parent,s.compact()?5:10);
    }
    void title() {
        int width=Math.min(456,Math.round(s.widthDp()*(s.widthDp()<540?.68f:.55f)));
        LinearLayout left=column(); left.setGravity(Gravity.CENTER_VERTICAL);
        int m=s.compact()?15:24;
        s.pad(left,m,6,m,6);
        ScrollView flow=scroll(left); flow.setFillViewport(true);
        s.safe.addView(flow,s.bounded(width,FULL,Gravity.LEFT|Gravity.CENTER_VERTICAL));
        ImageView title=new ImageView(s.host);
        title.setContentDescription("산성의 깃발");
        title.setImageBitmap(s.art.logo(s.host)); title.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int logoHeight=Math.min((width-2*m)/3,Math.max(54,s.heightDp()-158));
        left.addView(title,s.lp(FULL,logoHeight));
        s.gap(left,s.compact()?5:12);
        String progress=s.saved==null?"고구려  ·  네 전선의 산성을 지켜라":
                s.saved.stage.region+"   ·   "+(s.saved.ally!=null?s.saved.mode.title:Battle.HERO_NAMES[s.saved.heroType])+"   ·   "+
                        (s.saved.showdown?"결전":(s.saved.wave+1)+"차 공세");
        boolean advanced=s.saved==null && s.stars(0)>0;
        int next=advanced?s.nextMission():0;
        if(advanced)progress=next<0?"전장 "+(Battle.STAGES.length*Battle.Mode.values().length)+"곳 수비 완료":
                Battle.map(next).region+"   ·   "+Battle.Mode.values()[next/Battle.STAGES.length].title;
        TextView sub=line(left,progress,s.compact()?13:15,WHITE,true);
        sub.setGravity(Gravity.CENTER); sub.setShadowLayer(s.dp(3),0,2,0xff071b25);
        s.gap(left,s.compact()?7:16);
        Button start=s.button(s.saved!=null?"수비 이어하기":!advanced?"전역 시작":next<0?"전공록":"다음 임무",Art.RED,s::continueLatest);
        start.setBackground(s.art.plate(Art.RED)); start.setTextSize(s.compact()?17:19);
        start.setTypeface(Typeface.DEFAULT_BOLD); s.pad(start,18,10,18,0);
        left.addView(start,s.lp(FULL,s.compact()?54:62));
        s.gap(left,5);
        LinearLayout options=row();
        if(s.saved!=null || advanced) {
            buttonRow(options,s.button("전역 선택",Art.JADE,()->s.go(Page.CAMPAIGN)),1.12f); s.gap(options,5);
        }
        buttonRow(options,s.button("지휘 안내",Art.IRON,s::help),1.12f); s.gap(options,5);
        Button sound=s.button(s.cues.muted()?"소리 끔":"소리 설정",Art.IRON,s::soundOptions);
        buttonRow(options,sound,1);
        if(width<354 || s.getResources().getConfiguration().fontScale>1.15f) {
            for(int i=0;i<options.getChildCount();i++)
                if(options.getChildAt(i) instanceof Button) {
                    Button btn=(Button)options.getChildAt(i);
                    btn.setTextSize(13); s.pad(btn,4,0,4,0);
                }
        }
        left.addView(options,s.lp(FULL,48));
    }
    private void picture(FrameLayout holder,Bitmap art) {
        ImageView illustration=new ImageView(s.host);
        illustration.setImageBitmap(art); illustration.setScaleType(ImageView.ScaleType.CENTER_CROP);
        holder.addView(illustration,new FrameLayout.LayoutParams(FULL,FULL));
        View shade=new View(s.host);
        shade.setBackground(new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x0009161a,0x1709161a,0xb0091821,0xfc0d242a}));
        holder.addView(shade,new FrameLayout.LayoutParams(FULL,FULL));
    }
    View epilogue() {
        Bitmap art=s.art.epilogue(s.host,s.ending);
        boolean feast=s.ending==Ending.STANDARD || s.ending==Ending.FEAST || s.ending==Ending.SPRING || s.ending==Ending.HARVEST || s.ending==Ending.STARS;
        return new View(s.host) {
            private final Paint shade=new Paint();
            @Override protected void onSizeChanged(int w,int h,int oldW,int oldH) {
                if(h>0)shade.setShader(new LinearGradient(0,0,0,h,
                        new int[]{0x000a161b,0x710a161b,0xf3081b23,0xff081b23},
                        new float[]{.52f,.68f,.90f,1},Shader.TileMode.CLAMP));
            }
            @Override protected void onDraw(Canvas c) {
                // Give the two outermost faces in the wide feast painting space on tablets.
                int w=getWidth(),h=getHeight();
                int picture=Math.min(h,Math.round(w*(feast?.47f:.60f)));
                s.art.cover(c,art,w,picture,.5f);
                c.drawRect(0,0,w,h,shade);
            }
        };
    }
    void finale() {
        boolean compact=s.compact()||s.getResources().getConfiguration().fontScale>1.2f;
        int m=compact?12:24;
        LinearLayout footer=row();
        s.pad(footer,m,0,m,Math.max(compact?5:12,Math.round(s.gestureBottom/s.getResources().getDisplayMetrics().density)));
        footer.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout copy=column();
        copy.setGravity(Gravity.CENTER_VERTICAL);
        boolean night=s.ending==Ending.NIGHT;
        TextView title=line(copy,s.ending.title,compact?19:26,GOLD,true);
        title.setCompoundDrawablesRelative(s.art.badge(s.ending.token,s.dp(compact?27:36)),null,null,null);
        title.setCompoundDrawablePadding(s.dp(6));
        title.setShadowLayer(s.dp(3),0,2,0xff071420);
        s.gap(copy,2);
        String text=compact?"북소리가 멎고, 성문이 열렸다.":"마지막 북소리가 멎었다. 성문 너머로 아이들의 웃음소리가 돌아왔다.";
        if(s.ending==Ending.STANDARD)text=compact?"해진 깃발을 두 장수가 함께 묶었다.":"장검장이 매듭을 짓고 현무장이 줄을 당겼다. 해진 깃발이 다시 바람을 받았다.";
        if(night)text=compact?"두 길의 등불이 성문 앞에서 만났다.":"산길과 물길을 따라 돌아오던 등불이 마침내 성문 앞에서 만났다.";
        if(s.ending==Ending.FEAST)text=compact?"오늘은 여섯 자리가 모두 찼다.":"늘 한두 자리는 비어 있던 밥상에 오늘은 여섯 장수가 다 모였다.";
        if(s.ending==Ending.SPRING)text=compact?"봉화가 꺼진 자리에 연이 떴다.":"사방의 봉화가 꺼졌다. 그 자리에 아이들이 띄운 연이 보였다.";
        if(s.ending==Ending.HARVEST)text=compact?"오늘은 황소도 잔치의 주인공이다.":"마지막 수레가 성문을 넘었다. 아이들은 황소에게 꽃목걸이를 걸어 주었다.";
        if(s.ending==Ending.STARS)text=compact?"네 수호신이 성을 에워쌌다.":"두 자리로 지킨 산성마다 문장이 빛났다. 밤하늘에 네 수호신이 모습을 드러냈다.";
        TextView ending=line(copy,text,compact?13:15,WHITE,false);
        ending.setShadowLayer(s.dp(2),0,1,0xff04141e);
        footer.addView(copy,new LinearLayout.LayoutParams(0,WRAP,1));
        Ending following=null;
        for(int step=1;step<Ending.values().length;step++) {
            Ending scene=Ending.values()[(s.ending.ordinal()+step)%Ending.values().length];
            if(s.earned(scene)) { following=scene;break; }
        }
        if(following!=null) {
            final Ending next=following;
            s.gap(footer,compact?4:10);
            Button flip=s.button(next.button+" 보기",Art.JADE,()->s.finale(next));
            if(compact) { flip.setTextSize(13); s.pad(flip,3,0,3,0); }
            flip.setContentDescription(next.title+" 엔딩 보기");
            footer.addView(flip,s.lp(compact?88:110,50));
        } else if(s.ending==Ending.STANDARD && s.nextMission()>=0) {
            s.gap(footer,compact?4:10);
            Button next=s.button("다음 임무",Art.JADE,()->s.showMission(s.nextMission()));
            if(compact) { next.setTextSize(13);s.pad(next,3,0,3,0); }
            footer.addView(next,s.lp(compact?88:110,50));
        }
        s.gap(footer,m);
        boolean stars=s.ending==Ending.STARS;
        Button done=s.button(stars?"사신첩":"전공록",Art.RED,()->s.go(stars?Page.GUARDIANS:Page.RECORDS));
        footer.addView(done,s.lp(compact?102:135,50));
        s.safe.addView(footer,new FrameLayout.LayoutParams(FULL,WRAP,Gravity.BOTTOM));
    }
    void campaign() {
        LinearLayout body=row();
        s.safe.addView(body,new FrameLayout.LayoutParams(FULL,FULL));
        int w=s.widthDp(),h=s.heightDp();
        int panelWidth=Math.min(Math.round(w*.51f),Math.max(240,Math.min(452,Math.round(w*.395f))));
        s.grow(body,new CampaignMap(s),1);
        View seam=new View(s.host); seam.setBackgroundColor(0xffcba264); body.addView(seam,s.lp(2,FULL));
        LinearLayout detail=column(); body.addView(detail,s.lp(panelWidth,FULL));
        detail.setBackgroundColor(0xff0d242a);
        boolean showdown=s.mode==Battle.Mode.SHOWDOWN,twin=s.mode.paired();
        boolean siege=s.mode==Battle.Mode.SIEGE, four=s.encircled(s.chapter);
        boolean stories=s.mode.sideStory(),convoy=s.mode==Battle.Mode.CONVOY;
        int map=s.chapter+s.mode.ordinal()*Battle.STAGES.length;
        Battle.Stage ch=Battle.map(map);
        Battle record=s.currentSave();
        boolean cleared=s.stars(s.chapter)>0, open=s.chapter<=s.unlocked();
        boolean swap=record!=null && !s.sameTeam(record) && record.canRearrange();
        boolean resume=record!=null && (s.sameTeam(record) || swap);
        boolean small=s.compact() || panelWidth<290;
        int m=small?9:14;
        FrameLayout landscape=new FrameLayout(s.host); s.grow(detail,landscape,1);
        picture(landscape,s.mode==Battle.Mode.CAMPAIGN?s.art.front(s.host,s.chapter):s.art.pass(s.host,map));
        LinearLayout caption=column(); s.pad(caption,m,0,m,5);
        TextView title=line(caption,ch.title,small?19:24,WHITE,true); s.single(title);
        title.setTypeface(Typeface.DEFAULT_BOLD); title.setShadowLayer(s.dp(3),0,1,0xff081416);
        String format=showdown?"결전":twin || convoy?s.mode.title+" "+ch.waves+"회":ch.waves+"회 공세";
        String intro=ch.year+"년  ·  "+ch.region+"  ·  "+format;
        TextView meta=line(caption,intro,13,GOLD,true); s.single(meta);
        int space=s.dp(panelWidth-2*m)-2;
        if(meta.getPaint().measureText(intro)>space) {
            String shortLine=ch.year+"년 · "+ch.region+" · "+(showdown?"결전":ch.waves+"회");
            meta.setText(meta.getPaint().measureText(shortLine)<=space?shortLine:ch.region+" · "+format);
            meta.setContentDescription(intro);
        }
        landscape.addView(caption,new FrameLayout.LayoutParams(FULL,WRAP,Gravity.BOTTOM));
        if(cleared) {
            LinearLayout modes=row(); s.pad(modes,m,0,m,0);
            for(Battle.Mode mode:Battle.Mode.values()) {
                if(mode.sideStory()!=stories || mode==Battle.Mode.SIEGE && !four)continue;
                boolean active=mode==s.mode;
                Button tab=s.button(mode==Battle.Mode.SIEGE && panelWidth<300?"포위":mode.title,active?Art.PAPER:Art.IRON,()->{
                    if(s.mode!=mode){s.selectFront(s.chapter,mode);s.rebuild();}
                });
                tab.setSelected(active); tab.setTextSize(small?13:15); s.pad(tab,3,0,3,0);
                boolean roomy=panelWidth>=(four?413:342) && s.getResources().getConfiguration().fontScale<1.15f;
                if(stories) {
                    int score=s.sideBest(s.chapter,mode);
                    boolean cart=mode==Battle.Mode.CONVOY;
                    tab.setContentDescription(mode.title+(score>0?(cart?", 최고 호송 "+score+"짐":", 최고 성문 "+score+"/5"):""));
                    if(panelWidth>=280) {
                        tab.setCompoundDrawablesRelative(s.art.mark(cart?Art.Mark.CART:Art.Mark.MOON,s.dp(26)),null,null,null);
                        tab.setCompoundDrawablePadding(s.dp(4));
                    }
                } else if(mode==Battle.Mode.CAMPAIGN) {
                    tab.setContentDescription("전역, 별 "+s.stars(s.chapter)+"개");
                    if(roomy)tab.setCompoundDrawablesRelative(null,null,s.art.awards(s.stars(s.chapter),s.dp(16)),null);
                } else {
                    boolean seal=mode==Battle.Mode.SHOWDOWN;
                    boolean ring=mode==Battle.Mode.SIEGE;
                    int best=ring?s.siegeBest(s.chapter):s.defended(s.chapter);
                    boolean won=seal?s.conquered(s.chapter):best>0;
                    if(ring)tab.setContentDescription("포위전, 서쪽과 동쪽 방어");
                    if(won) {
                        tab.setContentDescription(seal?"결전, 인장 획득":mode.title+", 최고 성문 "+best+(ring?"/3":"/5"));
                        if(roomy || !four && panelWidth>=290)
                            tab.setCompoundDrawablesRelative(null,null,s.art.badge(seal?Art.SEAL:ring?Art.INNER_SEAL:Art.FLAG,s.dp(roomy?22:16)),null);
                    }
                }
                if(modes.getChildCount()>0)s.gap(modes,3);
                s.grow(modes,tab,mode==Battle.Mode.CAMPAIGN && roomy?1.18f:1f);
            }
            detail.addView(modes,s.lp(FULL,48));
        }
        LinearLayout info=column();
        s.pad(info,m,small?2:7,m,3);
        String objective=!open?Battle.STAGES[s.chapter-1].faction+" 전선을 지키면 열립니다.":
                siege?(s.siegeBest(s.chapter)>0?"최고 성문 "+s.siegeBest(s.chapter)+"/3":"성문 체력 3")+"  ·  동서 양쪽에서 내성을 지키세요.":
                twin?(s.defended(s.chapter)>0?"최고 성문 "+s.defended(s.chapter)+"/5":"성문 체력 5")+"  ·  두 길의 적을 막으세요.":
                showdown?"성문 체력 1  ·  공세 한 번\n단 한 명도 통과시키지 마세요.":ch.description;
        boolean concise=h<292 || (h<354 && s.getResources().getConfiguration().fontScale>1.12f);
        String summary=objective;
        if(concise && open) {
            String[] goals={"피란길을 지키세요","기병을 늦추세요","강둑을 사수하세요","충차를 막으세요"};
            summary=siege?"동서 방어 · "+(s.siegeBest(s.chapter)>0?"최고 "+s.siegeBest(s.chapter)+"/3":"성문 3"):
                    twin?"두 길 방어 · "+(s.defended(s.chapter)>0?"최고 "+s.defended(s.chapter)+"/5":"성문 5"):
                    showdown?"한 명도 통과 금지":goals[s.chapter];
        }
        if(stories) {
            int best=s.sideBest(s.chapter,s.mode);
            String note=best==0?"":convoy?"최고 "+best+"/9짐":"최고 성문 "+best+"/5";
            String action=convoy?"수레를 눌러 호위하세요. 아홉 짐 중 한 짐 이상 지키세요.":"등불 안의 공격 진지와 창병은 공격 속도가 55% 오릅니다.";
            objective=action+(note.isEmpty()?"":"  ·  "+note);
            summary=concise?(convoy?"수레 호위 · 한 짐 이상":"등불 안 공격 속도 +55%"):objective;
            int recruit=convoy?Battle.LOTUS:Battle.LANTERN;
            if(!s.available(recruit)) {
                String prize="첫 승리 · "+Battle.HERO_NAMES[recruit]+" 합류";
                objective=prize+". "+objective;
                summary=concise?prize:objective;
            }
        }
        if(cleared && s.mode==Battle.Mode.CAMPAIGN) {
            String badge=Battle.GUARDIANS[s.chapter];
            String prompt=s.guardian(s.chapter)?badge+" 획득  ·  사신첩 "+s.guardianCount()+"/4  ›":
                    badge+"  ·  두 터로 무피해  ›";
            Button goal=s.button(prompt,Art.JADE,()->s.go(Page.GUARDIANS));
            goal.setTextSize(small?13:15);s.pad(goal,5,0,6,0);
            goal.setCompoundDrawablesRelative(s.art.badge(Art.GUARDIAN+s.chapter,s.dp(small?29:34)),null,null,null);
            goal.setCompoundDrawablePadding(s.dp(3));
            goal.setContentDescription("사신첩, "+badge+(s.guardian(s.chapter)?" 문장 획득":" 문장 도전. 터 두 곳 이하, 성문 피해 없이 승리"));
            info.addView(goal,s.lp(FULL,48));
        } else {
            TextView brief=line(info,summary,small?13:15,open?WHITE:GOLD,false);
            if(concise)brief.setContentDescription(objective);
            brief.setLineSpacing(s.dp(2),1); brief.setMaxLines(3);
        }
        if(open && !(cleared && s.mode==Battle.Mode.CAMPAIGN && h<249)) {
            Battle.Aid aid=Battle.localAid(s.chapter);
            TextView effect=line(info,aid.title+(concise?" · ":"  ·  ")+(concise?aid.brief:aid.hint),13,MINT,true);
            effect.setCompoundDrawablePadding(s.dp(3));
            effect.setCompoundDrawablesRelative(s.art.mark(Art.SUPPORT[s.chapter],s.dp(small?19:23)),null,null,null);
            effect.setContentDescription("전선 지원 "+aid.title+", 공세마다 한 번. "+aid.hint);
        }
        if(!concise && h>=(cleared?324:279) && s.getResources().getConfiguration().fontScale<=1.25f) {
            s.gap(info,small?3:7);
            LinearLayout encounter=row(); encounter.setGravity(Gravity.CENTER_VERTICAL);
            encounter.setBackground(s.panel(0xff183438,0xff486057,6)); s.pad(encounter,5,2,5,2);
            int chapter=s.chapter;
            View portrait=new View(s.host) {
                final RectF frame=new RectF();
                @Override protected void onDraw(Canvas c) {
                    frame.set(0,0,getWidth(),getHeight()); s.art.drawScout(c,chapter,3,siege,frame);
                }
            };
            int side=small?36:45;
            encounter.addView(portrait,s.lp(side,side)); s.gap(encounter,6);
            LinearLayout labels=column();
            line(labels,ch.bossName,small?13:15,GOLD,true);
            String[] tactics={"방패에 강한 투석대","기병 돌진에는 감속","북소리로 주변 가속","반파되면 돌진"};
            line(labels,siege?Battle.LORDS[chapter].summary:tactics[chapter],13,MUTED,false);
            s.grow(encounter,labels,1); info.addView(encounter,s.lp(FULL,WRAP));
        }
        // Keep the field art, title and both action targets visible even with enlarged text.
        int infoLimit=Math.max(32,h-(cleared?171:123));
        if(cleared && s.mode==Battle.Mode.CAMPAIGN && h<249)infoLimit=Math.min(infoLimit,53);
        ScrollView descriptions=scroll(info);
        descriptions.measure(View.MeasureSpec.makeMeasureSpec(s.dp(panelWidth),View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(s.dp(infoLimit),View.MeasureSpec.AT_MOST));
        detail.addView(descriptions,new LinearLayout.LayoutParams(FULL,descriptions.getMeasuredHeight()));
        LinearLayout actions=row(); actions.setGravity(Gravity.CENTER_VERTICAL);
        s.pad(actions,m,0,m,0);
        String lead=Battle.HERO_NAMES[s.heroType];
        String other=twin?Battle.HERO_NAMES[s.allyType]:"";
        Button officer=s.button(twin?(small?"장수 2명 ▾":lead+"\n"+other+" ▾"):lead+"  ▾",Art.JADE,s::openOfficers);
        officer.setContentDescription("출전 장수 선택, "+lead+(twin?", 부장 "+other:""));
        if(twin && !small)officer.setTextSize(13);
        buttonRow(actions,officer,.78f); s.gap(actions,4);
        String next=!open?"잠김":resume?(showdown?"결전 이어하기":(record.wave+1)+"차 이어하기"):
                s.mode==Battle.Mode.CAMPAIGN?"출정":s.mode.title+" 출정";
        if(open && swap)next="진형 유지 출정";
        if(small && open && swap)next="진형 유지";
        else if(small && resume && showdown)next="이어하기";
        Button go=s.button(next,open?Art.RED:Art.IRON,()->s.begin(resume));
        s.pad(go,4,0,4,0); s.pad(officer,3,0,3,0);
        if(small) { officer.setTextSize(13); go.setTextSize(13); }
        s.disabled(go,open); buttonRow(actions,go,1.12f);
        detail.addView(actions,s.lp(FULL,48));
        s.gap(detail,Math.max(small?4:9,Math.round(s.gestureBottom/s.getResources().getDisplayMetrics().density)-12));
    }
    void guardians() {
        LinearLayout all=screenStack();
        int count=s.guardianCount();
        boolean shortForm=s.compact() || s.heightDp()<340 || s.getResources().getConfiguration().fontScale>1.2f;
        boolean tight=count==4 && s.heightDp()<309;
        header(all,"사신첩  "+count+"/4","전역 특별 목표",()->s.go(Page.CAMPAIGN));
        TextView rule=line(all,shortForm?"터 두 곳 이하로 전역 무피해 승리":"전역에서 터를 두 곳까지만 쓰고 성문 체력 12를 지키세요.",shortForm?14:18,GOLD,true);
        rule.setGravity(Gravity.CENTER);
        if(!shortForm) {
            TextView tip=line(all,"얻은 문장은 공세 전에 봉화를 눌러 장착하세요. 같은 터의 강화와 재건설은 자유입니다.",14,WHITE,false);
            tip.setGravity(Gravity.CENTER);
        }
        s.gap(all,shortForm?3:10);
        LinearLayout line=row(); s.grow(all,line,1);
        for(int i=0;i<Battle.STAGES.length;i++) {
            int index=i;
            if(i>0)s.gap(line,shortForm?4:10);
            boolean got=s.guardian(i),open=i<=s.unlocked();
            String faction=Battle.STAGES[i].faction,name=Battle.GUARDIANS[i];
            LinearLayout tile=column(); tile.setGravity(Gravity.CENTER);
            s.pad(tile,3,shortForm?2:8,3,3);
            s.grow(line,tile,1);
            tile.setBackground(s.panel(got?0xf02b493d:0xef142c34,got?0xffdeb364:0xff577070,10));
            ImageView image=new ImageView(s.host);
            image.setImageDrawable(s.art.badge(Art.GUARDIAN+i,s.dp(140)));
            image.setScaleType(ImageView.ScaleType.FIT_CENTER); image.setAlpha(got?1:.72f);
            s.grow(tile,image,1);
            if(!tight) {
                TextView title=line(tile,name+(got?" 획득":""),shortForm?14:18,got?GOLD:WHITE,true);
                title.setGravity(Gravity.CENTER);
                if(!shortForm)line(tile,Battle.Signal.values()[i+1].role,13,MUTED,false).setGravity(Gravity.CENTER);
            }
            String caption=tight?name+" · "+faction:faction+(open?" 전역":" 잠김");
            Button select=s.button(caption,got?Art.JADE:open?Art.RED:Art.IRON,()->{
                s.selectFront(index,Battle.Mode.CAMPAIGN);s.go(Page.CAMPAIGN);
            });
            select.setTextSize(shortForm?13:15);s.pad(select,2,0,2,0);
            if(tight)select.setTextColor(GOLD);
            select.setContentDescription(faction+" 전역, "+name+(got?" 획득":open?" 도전":" 잠김"));
            tile.addView(select,s.lp(FULL,48)); s.disabled(select,open);
            tile.setOnClickListener(v->{if(open)select.performClick();});
            tile.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        if(count==4) {
            s.gap(all,4);
            all.addView(s.button("사신이 깨어난 밤 보기",Art.RED,()->s.finale(Ending.STARS)),s.lp(FULL,48));
        }
    }
    int guideCount() { return GUIDE_TITLES.length; }
    private static final String[] GUIDE_TITLES={"진지 건설","장수 지휘","봉화와 지원","창병 소집",
            "수비영 집결","성문 방어","전장 이동","결전과 협공, 포위전","수레 호위","야습 등불","전술 전환","사신 도전"};
    static int fieldLesson(Battle.Mode mode) {
        return mode==Battle.Mode.CONVOY?8:mode==Battle.Mode.NIGHT?9:-1;
    }
    private static final String[] GUIDE_COPY={
            "초록 ＋는 건설 가능, 회색 ＋는 군량 부족, ↑는 강화 가능 표시입니다. 터에서 시설을 짧게 누르면 짓고 길게 누르면 사거리를 봅니다. 첫 공세 전 회수는 전액, 이후 철거는 70%를 돌려받습니다.",
            "장수나 왼쪽 아래 초상을 길목까지 끌어 놓으세요. 초상을 누르고 목적지를 찍어도 됩니다. 출정 전에는 ‘기술 시연’에서 장수 여덟 명의 네 번째 공격을 볼 수 있습니다.",
            "‘봉화’를 적에게 끌고 가서 원 안의 적 수를 확인한 뒤 놓으세요. 버튼으로 돌아오면 취소됩니다. 성문에 적이 다가왔을 때는 ‘성문 봉화’로 선두 주변을 바로 타격할 수 있습니다.",
            "‘창병’을 누르고 길목을 찍으면 아군 둘이 달려가 적을 막습니다. 공세마다 한 번 쓸 수 있습니다. 투석대 앞에 적을 모으는 데 유용합니다. 대장은 창병을 돌파합니다.",
            "수비영은 창병을 자동으로 보충합니다. 단계마다 한 명씩 늘어 최대 세 명이 길을 지킵니다. ‘집결지 이동’을 누르고 초록색 길을 찍어 배치할 위치를 바꾸세요.",
            "왼쪽 위 성문은 체력, 자루는 군량, 북은 공세 수입니다. ‘정찰’로 다음 공세를 확인하세요. ‘성문 위험’을 누르면 선두를 찾습니다. 적을 누르면 사거리 안의 장수와 진지가 그 적부터 공격합니다. 다시 누르면 해제합니다.",
            "한 손가락으로 빈 땅을 끌고 두 손가락으로 확대하거나 축소하세요. 오른쪽 위 ‘전체’로 처음 구도에 돌아갑니다. 명령을 내리던 중 두 손가락을 대면 조준을 취소하고 이동합니다.",
            "전역을 지키면 결전과 협공이 열립니다. 결전에서는 한 명도 놓치지 마세요. 협공에선 초록색 주장과 금색 부장을 따로 끌어 두 길을 지키세요.",
            "수레나 ‘호위’를 누르면 장수가 따라갑니다. 이때 돋보기를 누르면 수레를 따라 확대됩니다. 화면을 끌면 추적이, 장수를 옮기면 호위가 풀립니다. 성문을 지키면서 세 공세 동안 아홉 짐 중 한 짐 이상을 보내세요.",
            "주장과 부장을 끌어 공격 진지 옆에 두세요. 등불 안에 있는 진지와 창병은 공격 속도가 55% 오릅니다. 효과를 받는 진지에는 등롱이, 창병에게는 금빛 깃발이 보입니다.",
            "3단계 진지에서 ‘전환’을 누르면 군량을 쓰지 않고 전술을 바꿉니다. 적이 몰리면 넓게 공격하고 대장만 남으면 한 적에게 화력을 모으세요.",
            "전역에서 터를 두 곳까지만 사용하고 성문 체력 12를 지키면 문장을 얻습니다. 공세 전에 봉화를 눌러 얻은 문장의 힘을 고르세요. 선택은 다음 전투에도 유지되고 대기시간은 그대로입니다. 네 문장을 모으면 사신첩에서 결말이 열립니다."};
    private static final String[] GUIDE_TIPS={
            "사거리를 본 채 다른 터를 눌러 비교하세요. 초록 선은 닿는 길, 금빛은 강화 후 닿는 길입니다. 빈터의 ‘편성’에서 진지 10종을 시연하고, 아래 다섯 칸에 넣어 ‘완료’를 누르세요. 이미 지은 진지는 남습니다.",
            "",
            "공세가 시작되면 ‘정찰’이 전선별 지원으로 바뀝니다. 공세당 한 번 눌러 사용하세요. 백제는 나팔로 아군 가속, 신라는 돌풍으로 적 감속, 수는 급류로 밀어내기, 당은 불비로 강한 적 셋을 노립니다.",
            "공세가 끝나면 남은 지원병은 복귀합니다.",
            "진지를 강화하면 창병의 공격력도 올라갑니다.",
            "대장 체력판을 길게 눌러도 집중 공격합니다. 포위전 대장을 막기 좋은 순간에는 지원 버튼이 금색으로 바뀝니다.",
            "확대 중에는 오른쪽 아래 방향을 눌러 화면 밖 적을 찾으세요. 위쪽 대장 이름을 누르면 따라갑니다. 다시 누르거나 전장을 만지면 추적을 멈춥니다.",
            "같은 전선의 결전과 협공에서 모두 이기면 포위전이 열립니다. 두 장수를 나눠 동서에서 밀려오는 적을 막으세요. 전역을 지킨 전선은 ‘외전’ 지도에서도 열립니다.",
            "적이 수레에 붙으면 짐이 하나씩 사라집니다. 경고가 뜨면 창병을 불러도 됩니다. 무사히 보낸 한 짐마다 군량 10을 받습니다.",
            "두 등불을 겹쳐도 이득은 같습니다. 수비영은 건물 대신 길에 나간 창병을 등불에 넣으세요.",
            "쇠사슬대는 한 적을 얼릴 수 있습니다. 수비영의 방패 진형은 공격력이 절반으로 줄지만 두 배 오래 버팁니다.",
            "같은 터에서 강화하거나 다시 지어도 됩니다. 공세에 한 번 쓴 터는 철거해도 셉니다. 아직 공세에 쓰지 않은 터는 회수할 수 있습니다."};
    private void guideIndex(LinearLayout all) {
        boolean shortRows=s.heightDp()<315;
        for(int r=0;r<GUIDE_TITLES.length/4;r++) {
            if(r!=0)s.gap(all,shortRows?3:6);
            LinearLayout strip=row(); s.grow(all,strip,1);
            for(int col=0;col<4;col++) {
                final int n=r*4+col;
                if(col!=0) s.gap(strip,6);
                FrameLayout card=new FrameLayout(s.host);
                card.setBackground(s.panel(Art.INK,0,9)); card.setClipToOutline(true);
                if(shortRows) {
                    ImageView thumbnail=new ImageView(s.host);
                    thumbnail.setImageBitmap(s.art.lesson(s.host,n));
                    thumbnail.setScaleType(ImageView.ScaleType.CENTER_CROP);
                    int side=Math.min(61,Math.max(30,s.widthDp()/4-104));
                    card.addView(thumbnail,s.bounded(side,FULL,Gravity.START));
                } else picture(card,s.art.lesson(s.host,n));
                Button link=s.button(n==7?"추가 전투":GUIDE_TITLES[n],Art.IRON,()->{s.guidePage=n; s.rebuild();});
                if(n==7)link.setContentDescription("결전과 협공, 포위전 안내");
                link.setBackground(null); link.setTextColor(WHITE);
                link.setGravity(shortRows?Gravity.CENTER:Gravity.CENTER_HORIZONTAL|Gravity.BOTTOM);
                link.setTextSize(shortRows?13:s.compact()?14:17);
                if(shortRows)s.pad(link,Math.min(61,Math.max(30,s.widthDp()/4-104))+2,0,2,0);
                else s.pad(link,2,0,2,s.compact()?5:9);
                link.setShadowLayer(s.dp(2),0,1,Art.INK);
                card.addView(link,s.bounded(FULL,FULL,Gravity.CENTER));
                android.graphics.drawable.GradientDrawable rim=s.panel(0,0xb8d3af75,9);
                link.setForeground(new android.graphics.drawable.RippleDrawable(
                        android.content.res.ColorStateList.valueOf(0x54ffe394),rim,null));
                s.grow(strip,card,1);
            }
        }
    }
    void guide() {
        LinearLayout all=screenStack();
        int page=s.guidePage, lastPage=GUIDE_TITLES.length-1;
        boolean index=page<0;
        header(all,"지휘 안내",index?"궁금한 항목을 고르세요":(page+1)+" / "+GUIDE_TITLES.length,()->s.back());
        if(index) { guideIndex(all); return; }
        LinearLayout body=row(); body.setBackground(s.panel(0xf0122b32,0xff7d8e77,9)); s.grow(all,body,1);
        body.setClipToOutline(true);
        ImageView art=new ImageView(s.host);
        art.setImageBitmap(s.art.lesson(s.host,page)); art.setScaleType(ImageView.ScaleType.CENTER_CROP);
        int side=Math.min(s.widthDp()/3,Math.max(88,s.heightDp()-(s.compact()?119:134)));
        body.addView(art,s.lp(side,FULL));
        LinearLayout copy=column(); s.pad(copy,s.compact()?12:23,10,15,10);
        copy.setGravity(Gravity.CENTER_VERTICAL);
        line(copy,GUIDE_TITLES[page],s.compact()?20:25,GOLD,true);
        s.gap(copy,8);
        line(copy,GUIDE_COPY[page],s.compact()?15:17,WHITE,false).setLineSpacing(s.dp(3),1);
        s.gap(copy,9);
        String tip=page==1?Battle.HERO_NAMES[s.heroType]+" · "+Battle.HERO_HINTS[s.heroType]:GUIDE_TIPS[page];
        if(page==1 && s.allyType>=0)tip+="\n"+Battle.HERO_NAMES[s.allyType]+" · "+Battle.HERO_HINTS[s.allyType];
        line(copy,tip,s.compact()?13:15,MINT,false).setLineSpacing(s.dp(2),1);
        ScrollView instructions=scroll(copy); instructions.setFillViewport(true); s.grow(body,instructions,1);
        s.gap(all,5); LinearLayout arrows=row();
        Button prev=s.button("이전",Art.IRON,()->{s.guidePage--;s.rebuild();});
        s.disabled(prev,page>0); s.grow(arrows,prev,1); s.gap(arrows,6);
        s.grow(arrows,s.button(page==lastPage?"목록":"다음",Art.JADE,()->{
            s.guidePage=page==lastPage?-1:page+1;s.rebuild();
        }),1); s.gap(arrows,6);
        s.grow(arrows,s.button(s.guideReturn==Page.FIELD?"작전 복귀":"완료",Art.RED,s::closeGuide),1);
        all.addView(arrows,s.lp(FULL,48));
    }
    private void signalChoice(FrameLayout scrim) {
        int w=Math.min(640,s.widthDp()-12),h=Math.min(296,s.heightDp()-10);
        boolean small=h<251 || w<510 || s.getResources().getConfiguration().fontScale>1.15f;
        int margin=small?6:12;
        LinearLayout panel=column();s.pad(panel,margin,3,margin,4);
        panel.setElevation(s.dp(8));panel.setBackground(s.panel(0xfd14282f,0xffd4a96a,12));
        scrim.addView(panel,s.bounded(w,h,Gravity.CENTER));
        LinearLayout head=row();head.setGravity(Gravity.CENTER_VERTICAL);
        s.grow(head,s.label("봉화 선택",small?17:21,GOLD,true),1);
        head.addView(s.label("재사용 15초",13,MUTED,false),s.lp(WRAP,FULL));s.gap(head,8);
        Button cancel=s.button("취소",Art.IRON,s::unpause);s.pad(cancel,2,0,2,0);
        head.addView(cancel,s.lp(63,FULL));panel.addView(head,s.lp(FULL,48));
        LinearLayout row=row();s.grow(panel,row,1);
        LinearLayout foot=row();foot.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout desc=column();desc.setGravity(Gravity.CENTER_VERTICAL);
        TextView effect=line(desc,"",small?13:15,WHITE,true);
        effect.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        ScrollView help=scroll(desc);help.setFillViewport(true);s.grow(foot,help,1);
        s.gap(foot,5);
        Battle.Signal[] values=Battle.Signal.values();
        Battle.Signal[] pending={s.battle.signal()};
        Button done=s.button("장착",Art.RED,()->s.chooseSignal(pending[0]));s.pad(done,2,0,2,0);
        foot.addView(done,s.lp(small?76:108,48));
        panel.addView(foot,s.lp(FULL,small?55:63));
        LinearLayout[] tiles=new LinearLayout[values.length];
        Runnable preview=()->{
            Battle.Signal choice=pending[0];
            boolean earned=s.unlocked(choice);
            for(Battle.Signal option:values) {
                boolean marked=option==choice;
                LinearLayout tile=tiles[option.ordinal()];
                tile.setSelected(marked);
                tile.setBackground(s.panel(marked?0xff24594c:0xff0f2029,marked?GOLD:0xff4f666b,8));
            }
            String tip=earned?("피해 "+Math.round(choice.power*100)+"%  ·  "+choice.hint):
                    Battle.STAGES[choice.guardian()].faction+" 전역에서 터 두 곳 이하로 성문을 무피해로 지키세요.";
            effect.setText(tip);
            done.setText(!earned?"잠김":s.battle.signal()==choice?"확인":"장착");
            s.disabled(done,earned);
        };
        for(Battle.Signal option:values) {
            int i=option.ordinal();
            if(i>0)s.gap(row,small?3:6);
            boolean earned=s.unlocked(option);
            LinearLayout tile=tiles[i]=column();tile.setGravity(Gravity.CENTER);
            s.pad(tile,2,4,2,4);s.grow(row,tile,1);
            ImageView art=new ImageView(s.host);
            art.setScaleType(ImageView.ScaleType.FIT_CENTER);
            if(i==0)art.setImageDrawable(new OrderMedallion(s,2,0,false));
            else art.setImageDrawable(s.art.badge(Art.GUARDIAN+option.guardian(),s.dp(116)));
            art.setAlpha(earned?1f:.44f);s.grow(tile,art,1);
            TextView name=line(tile,option.name,small?14:17,earned?GOLD:MUTED,true);
            name.setGravity(Gravity.CENTER);
            if(h>=180) {
                TextView detail=line(tile,earned?option.role:"잠김",13,earned?WHITE:MUTED,false);
                detail.setGravity(Gravity.CENTER);s.single(detail);
            }
            tile.setContentDescription(option.name+", "+option.role+(earned?"":" 잠김"));
            tile.setFocusable(true);tile.setOnClickListener(v->{
                s.cues.play(Cues.TAP);pending[0]=option;preview.run();
            });
        }
        preview.run();
    }
    void modal() {
        for(int i=0;i<s.safe.getChildCount();i++) {
            View behind=s.safe.getChildAt(i);
            behind.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            behind.setFocusable(false);
            if(behind instanceof ViewGroup)
                ((ViewGroup)behind).setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
        }
        FrameLayout scrim=new FrameLayout(s.host);
        scrim.setClickable(true); scrim.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        scrim.setBackgroundColor(0xb60a171e);
        s.safe.addView(scrim,new FrameLayout.LayoutParams(FULL,FULL));
        if(s.sheet==Sheet.HEROES) { heroChoice(scrim); return; }
        if(s.sheet==Sheet.LINEUP) { new Muster(s).show(scrim); return; }
        if(s.sheet==Sheet.OPENING) { new Opening(s).show(scrim); return; }
        if(s.sheet==Sheet.BESTIARY) { new Bestiary(s).show(scrim); return; }
        if(s.sheet==Sheet.DRILL) { new TrainingYard(s).show(scrim); return; }
        if(s.sheet==Sheet.SIGNALS) { signalChoice(scrim); return; }
        if(s.sheet==Sheet.RESULT) {
            result(scrim);
            long delay=s.finishAt-android.os.SystemClock.uptimeMillis()-165;
            if(delay>0) {
                // An invisible card cannot receive a stray tap while the last attack lands.
                View card=scrim.getChildAt(0);
                card.setVisibility(View.INVISIBLE);
                scrim.setAlpha(0);
                scrim.postDelayed(()->{
                    if(scrim.getParent()!=s.safe)return;
                    card.setVisibility(View.VISIBLE);
                    scrim.animate().alpha(1).setDuration(165).start();
                },delay);
            }
            return;
        }
        if(s.sheet==Sheet.SOUND) { soundPanel(scrim); return; }
        int w=Math.min(s.widthDp()-16,s.compact()?430:490);
        int h=Math.min(s.heightDp()-12,222);
        LinearLayout card=column(); s.pad(card,14,10,14,10);
        card.setBackground(s.panel(0xfc142c34,0xffab8f64,10)); card.setElevation(s.dp(8));
        scrim.addView(card,s.bounded(w,h,Gravity.CENTER));
        String heading,sub;
        switch(s.sheet) {
            case PAUSE: heading="작전 일시정지"; sub=s.battle.stage.region+"  ·  "+(s.battle.showdown?"결전":s.battle.wave+" / "+s.battle.totalWaves+" 공세"); break;
            case RESTART: heading="이 전역을 처음부터?"; sub="현재 전역의 진형과 공세 기록을 새로 시작합니다."; break;
            case REPLACE: heading="장수를 바꿔 새로 시작할까요?"; sub="이 전선의 현재 모드만 처음부터 시작합니다."; break;
            default: throw new IllegalStateException("Unexpected menu "+s.sheet);
        }
        line(card,sub,13,GOLD,true);
        TextView title=line(card,heading,s.compact()?22:27,WHITE,true); title.setMaxLines(2);
        LinearLayout info=column(); s.pad(info,0,5,0,3); s.grow(card,scroll(info),1);
        if(s.sheet==Sheet.PAUSE) {
            boolean swap=s.battle.canRearrange();
            line(info,swap?"장수를 교체해도 진형은 유지됩니다.":
                    "공세 직전의 진형이 전선마다 저장됩니다.",14,MUTED,false);
            LinearLayout options=row();
            modalButton(options,s.cues.muted()?"소리 끔":"소리 설정",Art.IRON,s::soundOptions);
            modalButton(options,"지휘 안내",Art.IRON,s::help);
            if(swap)modalButton(options,"장수 교체",Art.JADE,s::openOfficers);
            card.addView(options,s.lp(FULL,48));
        } else if(s.sheet==Sheet.REPLACE) {
            Battle previous=s.currentSave();
            if(previous!=null) line(info,previous.stage.region+"  ·  "+Battle.HERO_NAMES[previous.heroType]+
                    "  ·  "+(previous.showdown?"결전":(previous.wave+1)+"차 공세")+"의 진형이 교체됩니다.",14,MUTED,false);
        }
        LinearLayout actions=row(); card.addView(actions,s.lp(FULL,48));
        if(s.sheet==Sheet.PAUSE) {
            modalButton(actions,"전역 선택",Art.IRON,s::leaveField);
            modalButton(actions,"처음부터",Art.IRON,()->{s.sheet=Sheet.RESTART;s.rebuild();});
            modalButton(actions,"계속",Art.JADE,s::unpause);
        } else {
            modalButton(actions,"취소",Art.IRON,()->s.back());
            modalButton(actions,s.sheet==Sheet.RESTART?"다시 시작":"출정",Art.RED,()->s.begin(false));
        }
    }
    private void soundPanel(FrameLayout scrim) {
        LinearLayout panel=column(); s.pad(panel,15,8,15,8);
        panel.setBackground(s.panel(0xff112930,0xffa88856,12)); panel.setElevation(s.dp(8));
        scrim.addView(panel,s.bounded(Math.min(s.widthDp()-20,455),Math.min(s.heightDp()-12,208),Gravity.CENTER));
        line(panel,"소리 설정",20,GOLD,true);
        LinearLayout items=column(); items.setGravity(Gravity.CENTER_VERTICAL);
        ScrollView levels=scroll(items); levels.setFillViewport(true); s.grow(panel,levels,1);
        SeekBar music=level(items,true), effects=level(items,false);
        LinearLayout buttons=row();
        Button mute=s.button(s.cues.muted()?"기본 음량":"모두 끄기",Art.IRON,()->{
            boolean restore=s.cues.muted();
            music.setProgress(restore?90:0); effects.setProgress(restore?95:0);
            s.cues.saveLevels(); s.cues.play(Cues.BUILD);
        });
        Runnable update=()->mute.setText(s.cues.muted()?"기본 음량":"모두 끄기");
        for(SeekBar bar:new SeekBar[]{music,effects}) {
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                public void onStartTrackingTouch(SeekBar slider) {}
                public void onProgressChanged(SeekBar slider,int progress,boolean fromUser) {
                    s.cues.volume(music.getProgress(),effects.getProgress());
                    ((TextView)slider.getTag()).setText(progress+"%");
                    update.run();
                }
                public void onStopTrackingTouch(SeekBar slider) {
                    s.cues.saveLevels();
                    if(slider==effects)s.cues.play(Cues.BUILD);
                }
            });
        }
        buttonRow(buttons,mute,1);
        modalButton(buttons,"완료",Art.JADE,()->s.back());
        panel.addView(buttons,s.lp(FULL,48));
    }
    private SeekBar level(LinearLayout parent,boolean song) {
        LinearLayout line=row(); line.setGravity(Gravity.CENTER_VERTICAL);
        String name=song?"배경음":"효과음";
        int current=s.cues.level(song);
        TextView label=s.label(name,14,WHITE,true), amount=s.label(current+"%",14,GOLD,true);
        amount.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);
        SeekBar slider=new SeekBar(s.host); slider.setContentDescription(name);
        slider.setTag(amount); slider.setMax(100); slider.setProgress(current);
        android.content.res.ColorStateList jade=android.content.res.ColorStateList.valueOf(MINT);
        slider.setProgressTintList(jade); slider.setThumbTintList(jade);
        line.addView(label,s.lp(64,FULL)); s.grow(line,slider,1);
        line.addView(amount,s.lp(62,FULL));
        parent.addView(line,s.lp(FULL,51));
        return slider;
    }
    private void result(FrameLayout scrim) {
        Battle b=s.battle;
        boolean won=b.phase==Battle.Phase.WON;
        boolean joined=s.recruitVictory();
        int w=Math.min(s.widthDp()-20,565), h=Math.min(s.heightDp()-16,325);
        boolean small=h<281 || w<446;
        int margin=small?10:15;
        LinearLayout card=column(); s.pad(card,2,2,2,2);
        card.setBackground(s.panel(0xff112930,won?GOLD:0xff799aa7,10));
        card.setClipToOutline(true); card.setElevation(s.dp(9));
        scrim.addView(card,s.bounded(w,h,Gravity.CENTER));
        FrameLayout header=new FrameLayout(s.host); s.grow(card,header,1);
        ImageView panorama=new ImageView(s.host);
        panorama.setImageBitmap(s.art.ending(s.host,b,joined)); panorama.setScaleType(ImageView.ScaleType.CENTER_CROP);
        header.addView(panorama,new FrameLayout.LayoutParams(FULL,FULL));
        View shade=new View(s.host);
        shade.setBackground(new android.graphics.drawable.GradientDrawable(
                android.graphics.drawable.GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xeb0b202c,0xb00b202c,0x140b202c,0x000b202c}));
        header.addView(shade,new FrameLayout.LayoutParams(FULL,FULL));
        LinearLayout headline=column(); s.pad(headline,margin,3,6,3);
        headline.setGravity(Gravity.CENTER_VERTICAL);
        line(headline,b.stage.region+"   ·   "+b.stage.faction+(b.mode==Battle.Mode.CAMPAIGN?" 전선":" "+b.mode.title),13,GOLD,true);
        boolean siege=b.mode==Battle.Mode.SIEGE;
        boolean stories=b.mode.sideStory(),convoy=b.wagon!=null;
        String heading=b.cargoLost()?"군량 유실":won?(stories?(convoy?"호송 성공":"야습 방어 성공"):siege?"내성 방어 성공":b.showdown?"결전 승리":b.mode==Battle.Mode.PINCER?"협공 방어 성공":"산성 방어 성공"):"성문 함락";
        TextView title=line(headline,heading,small?23:29,WHITE,true);
        title.setTypeface(Typeface.DEFAULT_BOLD); title.setShadowLayer(s.dp(3),0,2,0xdd0b151a);
        boolean twin=b.mode.paired();
        if(won) {
            TextView reward=line(headline,stories?(convoy?"호송 "+b.wagon.delivered+"/9짐":"등불 수호"):siege?"내성 수호":twin?"수비 깃발":b.showdown?"결전 인장":"",small?16:18,GOLD,true);
            reward.setContentDescription(stories?reward.getText():siege?"내성 수호":twin?"수비 깃발 획득":b.showdown?"결전 인장 획득":"별 "+b.stars()+"개 획득");
            reward.setCompoundDrawablePadding(s.dp(5));
            reward.setCompoundDrawablesRelative(stories?s.art.badge(convoy?Art.BALE:Art.MOON,s.dp(small?27:36)):b.showdown || twin?s.art.badge(siege?Art.INNER_SEAL:twin?Art.FLAG:Art.SEAL,s.dp(small?27:36)):
                    s.art.awards(b.stars(),s.dp(small?25:34)),null,null,null);
            reward.setShadowLayer(s.dp(3),0,2,0xdd0b151a);
        } else if(!b.cargoLost() && !b.lastBreach().isEmpty()) {
            TextView cause=line(headline,b.lastBreach()+" 돌파",small?14:16,0xffffc59a,true);
            cause.setCompoundDrawablePadding(s.dp(5));
            cause.setCompoundDrawablesRelative(s.hud.enemyBadge(b,b.breachKind,s.dp(small?26:34)),null,null,null);
            cause.setShadowLayer(s.dp(3),0,2,0xdd0b151a);
        }
        ScrollView banner=scroll(headline); banner.setFillViewport(true);
        header.addView(banner,new FrameLayout.LayoutParams(FULL,FULL));
        LinearLayout stats=row(); s.pad(stats,margin,4,margin,2);
        stat(stats,Art.Mark.GATE,"성문 "+b.lives+"/"+b.maxLives,won?MINT:0xffffaa90);
        stat(stats,Art.Mark.WAVE,"공세 "+b.wave+"/"+b.totalWaves,GOLD);
        stat(stats,Art.Mark.SCOUT,"처치 "+b.kills,WHITE);
        card.addView(stats,s.lp(FULL,small?31:36));
        boolean complete=won && (siege?s.allSieges():b.showdown && s.allSeals() || twin && s.allFlags());
        String verdict=won?(b.showdown?(complete?"네 결전의 인장을 모두 모았습니다.":"성문을 돌파한 적이 없습니다. 전역 지도에 인장을 새겼습니다."):
                s.chapter==3?"네 전선을 모두 지켰습니다. 각 산성에서 결전에 도전하세요.":
                Battle.STAGES[s.chapter+1].region+"에 출정하거나 이곳에서 결전에 도전하세요."):b.defenseTip();
        if(won && stories) {
            int best=s.sideBest(s.chapter,b.mode);
            verdict=s.sideComplete()?"여덟 길을 지켰습니다. 달맞이 잔치가 열립니다.":
                    (convoy?"최고 호송 "+best+"/9짐":"최고 성문 "+best+"/5")+"  ·  외전 "+s.sideCount()+"/8";
        }
        else if(won && siege)
            verdict=(complete?"네 내성을 모두 지켰습니다.":"동서 양쪽의 포위를 풀었습니다.")+"  ·  최고 성문 "+s.siegeBest(s.chapter)+"/3";
        else if(won && twin)
            verdict=(complete?"수비 깃발 네 개를 모았습니다.":"두 길을 모두 지켰습니다.")+"  ·  최고 성문 "+s.defended(s.chapter)+"/5";
        boolean offerSiege=won && !stories && !siege && (b.showdown || twin) && s.encircled(s.chapter) && s.siegeBest(s.chapter)==0;
        if(offerSiege)verdict="포위전 열림  ·  "+Battle.RINGS[s.chapter].region+"에서 내성을 지키세요.";
        if(joined) {
            String[] effects={"주변 진지와 창병 가속","주변 적 빙결","낙인으로 피해 +30%","주변 적 밀어내기","창병 회복","적 기술 봉인"};
            verdict=Battle.HERO_NAMES[s.joined]+" 합류  ·  4타마다 "+effects[s.joined-2];
        }
        if(won && s.finishedCollection)verdict="별과 인장, 깃발을 모두 모았습니다. 연회가 열립니다.";
        if(won && s.newGuardian) {
            String trophy=Battle.GUARDIANS[s.chapter]+" 문장 획득  ·  "+s.guardianCount()+"/4";
            verdict=joined?Battle.HERO_NAMES[s.joined]+" 합류  ·  "+trophy:trophy;
        }
        LinearLayout info=column(); s.pad(info,margin,1,margin,2);
        TextView tip=line(info,verdict,small?13:14,MUTED,false); tip.setGravity(Gravity.CENTER);
        if(s.newGuardian) {
            tip.setTextColor(GOLD);tip.setCompoundDrawablePadding(s.dp(4));
            tip.setCompoundDrawablesRelative(s.art.badge(Art.GUARDIAN+s.chapter,s.dp(small?28:38)),null,null,null);
            tip.setLayoutParams(s.lp(WRAP,WRAP)); info.setGravity(Gravity.CENTER);
        } else if(joined)tip.setTextColor(GOLD);
        ScrollView read=scroll(info); read.setFillViewport(true); info.setGravity(Gravity.CENTER);
        card.addView(read,s.lp(FULL,small?38:47));
        LinearLayout actions=row(); s.pad(actions,margin,0,margin,0);
        modalButton(actions,"전역 선택",Art.IRON,s::leaveField);
        if(won) {
            if(s.newGuardian && s.guardianCount()==4) {
                modalButton(actions,"사신첩",Art.JADE,()->{s.battle=null;s.go(Page.GUARDIANS);});
                modalButton(actions,"사신 보기",Art.RED,()->s.finale(Ending.STARS));
            } else if(s.finishedCollection) {
                modalButton(actions,"전공록",Art.JADE,()->{s.battle=null;s.go(Page.RECORDS);});
                modalButton(actions,"연회 보기",Art.RED,()->s.finale(Ending.FEAST));
            } else if(stories) {
                int next=s.nextSide();
                if(s.canLeadRecruit())modalButton(actions,Battle.HERO_NAMES[s.joined]+" 출전",Art.JADE,s::leadRecruit);
                else modalButton(actions,"전공록",Art.JADE,()->{s.battle=null;s.go(Page.RECORDS);});
                if(s.sideComplete())modalButton(actions,"달맞이 보기",Art.RED,()->s.finale(Ending.HARVEST));
                else if(next>=0)modalButton(actions,"다음 외전",Art.RED,()->{
                    s.selectFront(next/2,next%2==0?Battle.Mode.CONVOY:Battle.Mode.NIGHT);s.leaveField();
                });
                else modalButton(actions,"본편 지도",Art.RED,()->{s.selectFront(s.unlocked(),Battle.Mode.CAMPAIGN);s.leaveField();});
            } else if(siege) {
                int next=s.nextSiege();
                modalButton(actions,"전공록",Art.JADE,()->{s.battle=null;s.go(Page.RECORDS);});
                if(complete)modalButton(actions,"봄날 보기",Art.RED,()->s.finale(Ending.SPRING));
                else if(next>=0)modalButton(actions,"다음 포위전",Art.RED,()->{s.selectFront(next,Battle.Mode.SIEGE);s.leaveField();});
                else if(s.nextMission()>=0)modalButton(actions,"다음 임무",Art.RED,()->s.showMission(s.nextMission()));
                else modalButton(actions,"다시 방어",Art.RED,()->s.begin(false));
            } else if(b.mode==Battle.Mode.CAMPAIGN) {
                if(s.canLeadRecruit())modalButton(actions,Battle.HERO_NAMES[s.joined]+" 출전",Art.JADE,s::leadRecruit);
                else if(s.newGuardian)modalButton(actions,"사신첩",Art.JADE,()->{s.battle=null;s.go(Page.GUARDIANS);});
                else modalButton(actions,"결전 보기",Art.JADE,()->{s.selectFront(b.stageIndex,Battle.Mode.SHOWDOWN);s.leaveField();});
                if(s.chapter<3) modalButton(actions,"다음 전역",Art.RED,()->{s.selectFront(b.stageIndex+1,Battle.Mode.CAMPAIGN);s.leaveField();});
                else if(s.storyComplete())modalButton(actions,"본편 결말",Art.RED,()->s.finale(Ending.STANDARD));
                else modalButton(actions,"협공 보기",Art.RED,()->{s.selectFront(s.chapter,Battle.Mode.PINCER);s.leaveField();});
            } else {
                if(offerSiege)modalButton(actions,"포위전 보기",complete?Art.JADE:Art.RED,()->{s.selectFront(b.stageIndex,Battle.Mode.SIEGE);s.leaveField();});
                else modalButton(actions,"다시 방어",Art.JADE,()->s.begin(false));
                if(complete)modalButton(actions,"엔딩 보기",Art.RED,()->s.finale(twin?Ending.NIGHT:Ending.MORNING));
                else if(!offerSiege && b.showdown)modalButton(actions,"협공 보기",Art.RED,()->{s.selectFront(s.chapter,Battle.Mode.PINCER);s.leaveField();});
                else if(!offerSiege && twin && !s.conquered(s.chapter))
                    modalButton(actions,"결전 보기",Art.RED,()->{s.selectFront(s.chapter,Battle.Mode.SHOWDOWN);s.leaveField();});
                else if(!offerSiege && s.chapter<3 && s.stars(s.chapter+1)>0 && s.defended(s.chapter+1)==0)
                    modalButton(actions,"다음 협공",Art.RED,()->{s.selectFront(s.chapter+1,Battle.Mode.PINCER);s.leaveField();});
                else if(!offerSiege && s.nextMission()>=0)modalButton(actions,"다음 임무",Art.RED,()->s.showMission(s.nextMission()));
            }
        } else {
            if(!b.showdown && b.wave>1)
                modalButton(actions,"처음부터",Art.IRON,()->{s.sheet=Sheet.RESTART; s.rebuild();});
            modalButton(actions,b.showdown?"결전 재도전":b.wave+"차 재도전",Art.RED,()->s.begin(true));
        }
        card.addView(actions,s.lp(FULL,48)); s.gap(card,small?3:6);
    }
    private void stat(LinearLayout stats,Art.Mark mark,String text,int color) {
        TextView cell=s.label(text,13,color,true);
        cell.setGravity(Gravity.CENTER); s.single(cell);
        if(s.widthDp()>=470 && s.getResources().getConfiguration().fontScale<=1.3f) {
            cell.setCompoundDrawablePadding(s.dp(3));
            cell.setCompoundDrawablesRelative(s.art.mark(mark,s.dp(19)),null,null,null);
        }
        LinearLayout group=row();
        group.setGravity(Gravity.CENTER);
        group.addView(cell,s.lp(WRAP,FULL));
        s.grow(stats,group,1);
    }
    private void heroChoice(FrameLayout scrim) {
        int w=Math.min(s.widthDp()-16,1004),h=Math.min(s.heightDp()-12,386);
        float font=s.getResources().getConfiguration().fontScale;
        boolean tiny=w<510 || w<610 && font>1.2f,compact=h<280;
        int width=(w-18-(tiny?9:18))/4-5;
        int rowHeight=(h-68)/2-4;
        int textWidth=Math.max(83,Math.round(59*font)+6);
        boolean roster=width-textWidth>=38 && rowHeight>=68;
        LinearLayout card=column(); s.pad(card,9,5,9,8);
        card.setBackground(s.panel(0xff142c34,0xffb69763,9));
        scrim.addView(card,s.bounded(w,h,Gravity.CENTER));
        LinearLayout head=row(); head.setGravity(Gravity.CENTER_VERTICAL);
        boolean pair=s.pendingAlly>=0;
        if(pair) {
            for(int role=0;role<2;role++) {
                final boolean ally=role==1, editing=ally==s.editAlly;
                String job=ally?"부장":"주장";
                String who=Battle.HERO_NAMES[ally?s.pendingAlly:s.pendingLead];
                Button post=s.button(job+(w<510?"\n":"  ")+who+(editing?" ▾":""),editing?Art.PAPER:Art.IRON,()->{
                    s.editAlly=ally; s.rebuild();
                });
                post.setTextSize(tiny||compact?13:15); s.pad(post,3,0,3,0);
                post.setContentDescription(job+" 변경, 현재 "+who);
                post.setSelected(editing); s.grow(head,post,1); s.gap(head,4);
            }
        } else {
            TextView heading=s.label("출전 장수",compact?18:22,GOLD,true);
            head.addView(heading,s.lp(WRAP,FULL)); s.gap(head,10);
            TextView info=s.label(tiny?"4타마다 기술":"네 번째 공격마다 고유 기술 발동",13,MUTED,true);
            info.setMaxLines(2); s.grow(head,info,1);
        }
        Button drill=s.button(tiny?"시연":"기술 시연",Art.JADE,()->s.openDrill(s.editAlly?s.pendingAlly:s.pendingLead));
        drill.setContentDescription("장수 기술 시연, 연무장 열기");
        drill.setTextSize(tiny||compact?13:15); s.pad(drill,1,0,1,0);
        head.addView(drill,s.lp(tiny?51:86,48));s.gap(head,4);
        Button close=s.button(pair?"취소":"닫기",Art.IRON,()->s.back()); s.pad(close,3,0,3,0);
        head.addView(close,s.lp(tiny?52:62,48));
        if(pair) {
            s.gap(head,4);
            Button done=s.button("완료",Art.RED,s::applyOfficers); s.pad(done,3,0,3,0);
            head.addView(done,s.lp(tiny?54:82,48));
        }
        card.addView(head,s.lp(FULL,48)); s.gap(card,3);
        LinearLayout cards=null;
        for(int i=0;i<Battle.HERO_NAMES.length;i++) {
            final int n=i;
            if(i%4==0) {
                if(i!=0)s.gap(card,4);
                cards=row(); s.grow(card,cards,1);
            } else s.gap(cards,tiny?3:6);
            boolean ally=s.pendingAlly==i,active=s.pendingLead==i || ally,available=s.available(i);
            String role=available?Battle.HERO_ROLE[i]:s.unlockHint(i);
            if(width<181 && available) {
                if(i==1)role="원거리";
                if(i==Battle.LANTERN)role="기술 봉인";
            }
            String name=Battle.HERO_NAMES[i];
            LinearLayout hero=roster?row():column();
            s.grow(cards,hero,1);
            hero.setBackground(s.panel(ally?0xff5d4426:active?0xff25574e:0xff0b1e28,
                    active?(ally?GOLD:MINT):0xff997d58,8));
            s.pad(hero,2,2,2,2); hero.setClipToOutline(true);
            ImageView portrait=new ImageView(s.host);
            portrait.setImageBitmap(s.art.hero(s.host,i)); portrait.setScaleType(ImageView.ScaleType.CENTER_CROP);
            if(!available) {
                android.graphics.ColorMatrix matrix=new android.graphics.ColorMatrix();
                matrix.setSaturation(.22f);portrait.setColorFilter(new ColorMatrixColorFilter(matrix));
                portrait.setAlpha(.73f);
            }
            FrameLayout picture=new FrameLayout(s.host);
            picture.addView(portrait,s.bounded(FULL,FULL,Gravity.CENTER));
            if(active || !available) {
                ImageView icon=new ImageView(s.host);
                icon.setImageDrawable(s.art.badge(active?Art.CHECK:Art.LOCK,s.dp(20)));
                picture.addView(icon,s.bounded(20,20,Gravity.BOTTOM|Gravity.END));
            }
            LinearLayout details=hero;
            if(roster) {
                int imageWidth=Math.min(width-textWidth,Math.round(width*.51f));
                hero.addView(picture,s.lp(imageWidth,FULL));
                details=column(); details.setGravity(Gravity.CENTER);
                s.grow(hero,details,1);
            } else s.grow(hero,picture,1);
            if(roster || rowHeight>=117) {
                TextView tooltip=line(details,role,width>=193?15:13,available?WHITE:GOLD,true);
                tooltip.setGravity(Gravity.CENTER); s.single(tooltip);
            }
            if(roster && h>=312 && width>=175 && font<=1.2f) {
                TextView skill=line(details,Battle.HERO_SKILL[i],13,MINT,false); skill.setGravity(Gravity.CENTER);
            }
            Button choose=s.button(name,ally?Art.PAPER:active?Art.JADE:Art.IRON,()->s.chooseHero(n));
            choose.setTextSize(compact||width<180?13:16);
            choose.setSelected(active); s.pad(choose,2,0,2,0);
            details.addView(choose,s.lp(FULL,48));
            String job=pair?(s.editAlly?"부장":"주장")+"으로 지정, ":"";
            choose.setContentDescription(name+(available?" 선택, "+job+Battle.HERO_HINTS[i]:" 잠김, "+role+" 시 합류"));
            s.disabled(choose,available);
            hero.setOnClickListener(v->{ if(choose.isEnabled()) choose.performClick(); });
            hero.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            hero.setOnLongClickListener(v->{s.openDrill(n);return true;});
            choose.setOnLongClickListener(v->{s.openDrill(n);return true;});
            if(!available) {
                hero.setOnClickListener(v->s.openDrill(n));
                choose.setClickable(false);
                choose.setLongClickable(false);
            }
        }
    }
    void modalButton(LinearLayout bar,String text,int type,Runnable action) {
        if(bar.getChildCount()>0) s.gap(bar,5);
        s.grow(bar,s.button(text,type,action),1);
    }
}
