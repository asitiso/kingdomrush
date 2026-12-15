package kr.sanseong.game;

import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import java.io.InputStream;
import java.io.IOException;

/** Original plates use a three-slice so rivets and corners keep their shape on narrow buttons. */
final class Art {
    enum Mark {
        GATE("gate"), STORES("stores"), WAVE("wave"), SCOUT("scout"),
        ZOOM("zoom"), PAUSE("pause"), WARNING("warning"), MARCH("march"),
        HORN("aid0"), WIND("aid1"), WATER("aid2"), FIRE("aid3"),
        CART("cart"), MOON("moon"), BALE("bale");
        final String file;
        Mark(String file) { this.file = file; }
    }
    static final Mark[] SUPPORT={Mark.HORN,Mark.WIND,Mark.WATER,Mark.FIRE};
    static final int RED = 0, JADE = 1, IRON = 2, PAPER = 3;
    static final int INK = 0xff10232b, MILK = 0xfffaf3dd, GOLD = 0xfff5cb79,
            PALE = 0xffc1d3d2, MINT = 0xff9be2ca;
    private Bitmap cover,logo;
    Bitmap forts;
    final Bitmap orders,extraOrders,veteranOrders,festivalOrders;
    static final int STAR=0, EMPTY=1, SEAL=2, LOCK=3, CHECK=4, FLAG=5, INNER_SEAL=6, BALE=7, MOON=8;
    static final int GUARDIAN=9;
    final Bitmap guardians;
    private final Bitmap insignia,innerSeal;
    private final Rect[] crests=new Rect[4];
    private final Bitmap[] commands=new Bitmap[6];
    private final Rect[] tokens = new Rect[6];
    private Bitmap campaign,nightMap,outposts;
    private Bitmap ranks,adversaries,visitors;
    private final Path portraitClip=new Path();
    private final Paint portraitRim=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Bitmap[] lessons=new Bitmap[12];
    private Bitmap pass;
    private int passIndex=-1;
    private Bitmap ending;
    private Bitmap epilogue;
    private Bitmap training;
    private CommandScreen.Ending scene;
    private String resultArt;
    private final Bitmap[] fronts = new Bitmap[4], plates = new Bitmap[4], heroes = new Bitmap[Battle.HERO_NAMES.length];
    private final Bitmap[] marks = new Bitmap[Mark.values().length];
    private final android.content.res.Resources resources;
    private final Bitmap[] fieldPlates=new Bitmap[4];
    private final Paint imagePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Rect frame = new Rect();
    private final RectF target = new RectF();

    Art(Context context) {
        resources = context.getResources();
        orders = load(context, "ui/orders.png");
        extraOrders=load(context,"ui/orders2.png");
        veteranOrders=load(context,"ui/orders3.png");
        festivalOrders=load(context,"ui/orders4.png");
        insignia = load(context, "ui/insignia.png");
        innerSeal=load(context,"ui/inner_seal.png");
        guardians=load(context,"ui/guardians.png");
        for(int i=0;i<crests.length;i++) {
            int w=guardians.getWidth()/2,h=guardians.getHeight()/2;
            crests[i]=new Rect(i%2*w,i/2*h,i%2*w+w,i/2*h+h);
        }
        Bitmap commandSheet=load(context,"ui/command_icons.png");
        int side=commandSheet.getWidth()/3;
        for(int i=0;i<commands.length;i++)
            commands[i]=Bitmap.createBitmap(commandSheet,i%3*side,i/3*side,side,side);
        for(int i=0;i<tokens.length;i++) {
            int col=i%3,row=i/3,w=insignia.getWidth()/3,h=insignia.getHeight()/2;
            tokens[i]=new Rect(col*w,row*h,(col+1)*w,(row+1)*h);
        }
        for (Mark glyph : Mark.values()) {
            marks[glyph.ordinal()] = load(context, "ui/marks/" + glyph.file + ".png");
        }
        String[] names = {"red", "jade", "iron", "paper"};
        for (int i = 0; i < 4; i++) {
            plates[i] = load(context, "ui/" + names[i] + ".png");
            fieldPlates[i]=load(context,"ui/field_"+names[i]+".png");
        }
    }
    private static Bitmap load(Context context, String name) {
        try (InputStream in = context.getAssets().open(name)) {
            BitmapFactory.Options opts = new BitmapFactory.Options();
            opts.inScaled = false;
            Bitmap b = BitmapFactory.decodeStream(in, null, opts);
            if (b == null) throw new IllegalStateException("Unreadable artwork: " + name);
            return b;
        } catch (IOException e) { throw new IllegalStateException("Missing artwork: " + name, e); }
    }
    Bitmap title(Context context) {
        if(cover==null)cover=load(context,"cover.jpg");
        return cover;
    }
    Bitmap logo(Context context) {
        if(logo==null)logo=load(context,"ui/logo.png");
        return logo;
    }
    Bitmap front(Context context,int id) {
        if(fronts[id]==null)fronts[id]=load(context,"fronts/"+id+".jpg");
        return fronts[id];
    }
    Bitmap hero(Context context,int id) {
        if(heroes[id]==null)heroes[id]=load(context,"heroes/"+id+".jpg");
        return heroes[id];
    }
    Bitmap training(Context context) {
        if(training==null)training=load(context,"ui/trainingyard.jpg");
        return training;
    }
    private Bitmap wildpaths;
    Bitmap wildpaths(Context context) {
        if(wildpaths==null)wildpaths=load(context,"ui/wildpaths.jpg");
        return wildpaths;
    }
    void prepare(Context context,CommandScreen.Page page,CommandScreen.Sheet sheet) {
        if(sheet!=CommandScreen.Sheet.DRILL)training=null;
        if(sheet!=CommandScreen.Sheet.BESTIARY)wildpaths=null;
        if(page==CommandScreen.Page.CAMPAIGN || page==CommandScreen.Page.FIELD) {
            if(adversaries==null)adversaries=load(context,"ui/adversaries.jpg");
        }
        if(page==CommandScreen.Page.FIELD || sheet==CommandScreen.Sheet.BESTIARY) {
            if(adversaries==null)adversaries=load(context,"ui/adversaries.jpg");
            if(ranks==null)ranks=load(context,"ui/ranks.jpg");
            if(visitors==null)visitors=load(context,"ui/fieldguide.jpg");
        }
        if((page==CommandScreen.Page.RECORDS || page==CommandScreen.Page.CAMPAIGN) && forts==null)
            forts=load(context,"ui/forts.png");
        // Views may still be referenced by the render thread. Let Android retire detached bitmaps.
        if(page!=CommandScreen.Page.GUIDE)java.util.Arrays.fill(lessons,null);
        if(page!=CommandScreen.Page.FINALE)epilogue=null;
        if(page!=CommandScreen.Page.FIELD)ending=null;
        if(page==CommandScreen.Page.FIELD) {
            campaign=pass=cover=logo=forts=nightMap=outposts=null;
            passIndex=-1;
            java.util.Arrays.fill(fronts,null);
            if(sheet!=CommandScreen.Sheet.HEROES && sheet!=CommandScreen.Sheet.DRILL)java.util.Arrays.fill(heroes,null);
        }
    }
    Bitmap sideMap(Context context) {
        campaign=null;
        if(nightMap==null)nightMap=load(context,"side_map.jpg");
        posts(context);
        return nightMap;
    }
    Bitmap posts(Context context) {
        if(outposts==null)outposts=load(context,"ui/posts.png");
        return outposts;
    }
    Bitmap map(Context context) {
        nightMap=null;
        if(campaign==null) campaign=load(context,"campaign.jpg");
        return campaign;
    }
    Bitmap lesson(Context context,int page) {
        if(lessons[page]==null)lessons[page]=load(context,"ui/lesson"+page+".jpg");
        return lessons[page];
    }
    Bitmap pass(Context context,int index) {
        if(passIndex!=index) {
            pass=load(context,"fronts/"+index+".jpg");
            passIndex=index;
        }
        return pass;
    }
    Bitmap epilogue(Context context,CommandScreen.Ending next) {
        if(epilogue==null || scene!=next) {
            epilogue=load(context,"ui/"+next.file+".jpg");
            scene=next;
        }
        return epilogue;
    }
    Bitmap ending(Context context,Battle b,boolean joined) {
        boolean won=b.phase==Battle.Phase.WON;
        String key=won?"victory":"defeat";
        if(joined)key="recruit"+(b.mode==Battle.Mode.CONVOY?4:b.mode==Battle.Mode.NIGHT?5:b.stageIndex);
        else if(b.mode==Battle.Mode.NIGHT)key=won?"watch_won":"watch_lost";
        else if(b.mode==Battle.Mode.CONVOY && won)key="supplied";
        else if(b.cargoLost())key="cargo_lost";
        if(ending==null || !key.equals(resultArt)) {
            ending=load(context,"ui/"+key+".jpg");
            resultArt=key;
        }
        return ending;
    }
    void cover(Canvas canvas, Bitmap bitmap, int w, int h, float anchorX) {
        float scale = Math.max((float) w / bitmap.getWidth(), (float) h / bitmap.getHeight());
        int cw = Math.min(bitmap.getWidth(), Math.max(1, Math.round(w / scale)));
        int ch = Math.min(bitmap.getHeight(), Math.max(1, Math.round(h / scale)));
        int left = Math.round((bitmap.getWidth() - cw) * anchorX);
        int top = (bitmap.getHeight() - ch) / 2;
        frame.set(left, top, left+cw, top+ch); target.set(0, 0, w, h);
        canvas.drawBitmap(bitmap, frame, target, imagePaint);
    }
    Drawable plate(int type) { return new Tablet(plates[type]); }
    Drawable fieldPlate(int type) { return new Tablet(fieldPlates[type]); }
    void token(Canvas c,int value,float cx,float cy,float side) {
        float r=side*.5f;
        target.set(cx-r,cy-r,cx+r,cy+r);
        if(value>=GUARDIAN)c.drawBitmap(guardians,crests[value-GUARDIAN],target,imagePaint);
        else if(value==INNER_SEAL)c.drawBitmap(innerSeal,null,target,imagePaint);
        else if(value==BALE || value==MOON)c.drawBitmap(marks[(value==MOON?Mark.MOON:Mark.BALE).ordinal()],null,target,imagePaint);
        else c.drawBitmap(insignia,tokens[value],target,imagePaint);
    }
    Drawable badge(int value,int side) { return ribbon(value,side,false); }
    Drawable command(int index,int side) {
        BitmapDrawable badge=new BitmapDrawable(resources,commands[index]);
        badge.setFilterBitmap(true);
        badge.setBounds(0,0,side,side);
        return badge;
    }
    Drawable awards(int stars,int side) { return ribbon(stars,side,true); }
    private Drawable ribbon(int value,int side,boolean row) {
        Drawable emblem=new Drawable() {
            @Override public int getIntrinsicWidth() { return row?side*3:side; }
            @Override public int getIntrinsicHeight() { return side; }
            @Override public void draw(Canvas c) {
                Rect r=getBounds();
                if(row)for(int i=0;i<3;i++)
                    token(c,i<value?STAR:EMPTY,r.exactCenterX()+(i-1)*side*.91f,r.exactCenterY(),side);
                else token(c,value,r.exactCenterX(),r.exactCenterY(),side);
            }
            @Override public void setAlpha(int a) {}
            @Override public void setColorFilter(ColorFilter f) {}
            @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
        };
        emblem.setBounds(0,0,emblem.getIntrinsicWidth(),side);
        return emblem;
    }

    // Columns are fronts. The second atlas holds specialists, commanders, then siege lords.
    void drawScout(Canvas canvas,int front,int kind,boolean siege,RectF box) {
        Bitmap sheet=kind>=Battle.ADEPT?visitors:kind<3?ranks:adversaries;
        int row=kind>=Battle.ADEPT?kind-Battle.ADEPT:kind<3?kind:kind==Battle.VANGUARD?0:siege?2:1;
        int size=sheet.getWidth()/4;
        frame.set(front*size+2,row*size+2,(front+1)*size-2,(row+1)*size-2);
        float side=Math.min(box.width(),box.height());
        float rim=Math.max(1,side*.038f),half=(side-rim)*.5f,corner=side*.20f;
        target.set(box.centerX()-half,box.centerY()-half,box.centerX()+half,box.centerY()+half);
        portraitClip.rewind();
        portraitClip.addRoundRect(target,corner,corner,Path.Direction.CW);
        canvas.save(); canvas.clipPath(portraitClip);
        canvas.drawBitmap(sheet,frame,target,imagePaint);
        canvas.restore();
        portraitRim.setStyle(Paint.Style.STROKE);
        portraitRim.setStrokeWidth(rim);
        portraitRim.setColor(kind==3?0xffffbd60:kind>=Battle.ADEPT?0xffabdbfb:kind==Battle.VANGUARD?0xffd4e494:0xffc1a077);
        canvas.drawRoundRect(target,corner,corner,portraitRim);
    }
    Bitmap cartMark() { return marks[Mark.CART.ordinal()]; }
    /** Returns an independent drawable sharing a decoded, transparent bitmap with other controls. */
    Drawable mark(Mark glyph, int sidePx) {
        if (sidePx < 1) throw new IllegalArgumentException("A mark needs positive pixel bounds");
        BitmapDrawable icon = new BitmapDrawable(resources, marks[glyph.ordinal()]) {
            @Override public int getIntrinsicWidth() { return sidePx; }
            @Override public int getIntrinsicHeight() { return sidePx; }
        };
        icon.setFilterBitmap(true);
        icon.setBounds(0, 0, sidePx, sidePx);
        return icon;
    }

    private static final class Tablet extends Drawable {
        final Bitmap b;
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
        final Rect src = new Rect(), dst = new Rect();
        int opacity = 255;
        boolean pressed, enabled = true;
        Tablet(Bitmap image) { b = image; }
        @Override public boolean isStateful() { return true; }
        @Override protected boolean onStateChange(int[] states) {
            boolean down = false, active = false;
            for (int state : states) {
                if (state == android.R.attr.state_pressed || state == android.R.attr.state_focused) down = true;
                if (state == android.R.attr.state_enabled) active = true;
            }
            if (down == pressed && active == enabled) return false;
            pressed = down; enabled = active; invalidateSelf(); return true;
        }
        @Override public void draw(Canvas c) {
            Rect d = getBounds();
            if (d.isEmpty()) return;
            int bw = b.getWidth(), bh = b.getHeight(), cap = Math.min(bw/4, bh/2);
            int side = Math.min(d.width()/3, Math.round(d.height() * (float)cap / bh));
            p.setAlpha(enabled ? opacity : opacity * 2 / 3);
            slice(c, 0, cap, d.left, d.left+side, d);
            slice(c, cap, bw-cap, d.left+side, d.right-side, d);
            slice(c, bw-cap, bw, d.right-side, d.right, d);
            if (pressed) {
                p.setColor(0x38ffdc9d);
                c.drawRoundRect(d.left+3, d.top+3, d.right-3, d.bottom-3, 7, 7, p);
                p.setColor(0xffffffff);
            }
        }
        void slice(Canvas c, int a, int bEnd, int x, int to, Rect box) {
            src.set(a, 0, bEnd, b.getHeight());
            dst.set(x, box.top, to, box.bottom); c.drawBitmap(b, src, dst, p);
        }
        @Override public void setAlpha(int alpha) { opacity = alpha; invalidateSelf(); }
        @Override public void setColorFilter(ColorFilter filter) { p.setColorFilter(filter); invalidateSelf(); }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
