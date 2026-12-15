package kr.sanseong.game;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.AssetFileDescriptor;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.Build;
import java.util.Random;
import java.io.IOException;

final class Cues {
    static final int TAP=0, BUILD=1, MARCH=2, SIGNAL=3, BREACH=4, WIN=5, LOSS=6,
            BOW=7, STONE=8, CLASH=9, SKILL=10, SUPPORT=SKILL+6;
    private static final String[] NAMES={"tap","build","march","signal","breach","win","loss",
            "bow","stone","clash","sweep","volley","rally","frost","falcon","bulwark","horn","wind","tide","fire",
            "thunder","raise","crown","switch","focus"};
    private static final int THUNDER=SUPPORT+Battle.Aid.values().length;
    static final int RAISE=THUNDER+1, CROWN=THUNDER+2, SWITCH=THUNDER+3, FOCUS=THUNDER+4;
    private final SoundPool pool = new SoundPool.Builder().setMaxStreams(4)
            .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build();
    private final int[] ids = new int[NAMES.length];
    private final SharedPreferences prefs;
    private final Score score;
    private final Random variation=new Random();
    private final AudioManager manager;
    private final AudioManager.OnAudioFocusChangeListener listener=this::focus;
    private AudioFocusRequest request;
    private boolean awake, focused, requested, closed;
    private int music, effects, intensity;
    private float musicGain, effectsGain;
    static final int REST=0, BATTLE=1, CHIEF=2, WAIT=3, END=4;

    Cues(Context context, SharedPreferences prefs) {
        this.prefs=prefs;
        manager=(AudioManager)context.getSystemService(Context.AUDIO_SERVICE);
        score=new Score(context.getAssets());
        boolean wasEnabled=prefs.getBoolean("sound",true);
        music=bound(prefs.getInt("musicVolume",wasEnabled?90:0));
        effects=bound(prefs.getInt("effectsVolume",wasEnabled?95:0));
        musicGain=gain(music); effectsGain=gain(effects);
        for (int i=0;i<NAMES.length;i++) {
            try (AssetFileDescriptor fd=context.getAssets().openFd("audio/"+NAMES[i]+".wav")) {
                ids[i]=pool.load(fd,1);
            } catch (IOException e) { android.util.Log.w("SanseongAudio", NAMES[i],e); }
        }
    }
    private static int bound(int n) { return Math.max(0,Math.min(100,n)); }
    // Leave 2.2 dB of shared headroom for short attacks over a loud downbeat.
    private static float gain(int percent) { return .775f*percent*percent*.0001f; }
    int level(boolean song) { return song?music:effects; }
    boolean muted() { return music==0 && effects==0; }
    void volume(int song,int fx) {
        music=bound(song); effects=bound(fx);
        musicGain=gain(music); effectsGain=gain(effects);
        if(muted()) releaseFocus(); else obtainFocus();
        mix();
    }
    void saveLevels() {
        prefs.edit().putInt("musicVolume",music).putInt("effectsVolume",effects)
                .putBoolean("sound",!muted()).apply();
    }
    private void focus(int change) {
        if(closed || !requested) return;
        focused=change==AudioManager.AUDIOFOCUS_GAIN;
        if(!focused) pool.autoPause();
        if(change==AudioManager.AUDIOFOCUS_LOSS) requested=false;
        mix();
    }
    @SuppressWarnings("deprecation")
    private void obtainFocus() {
        if(!awake || requested || closed || muted())return;
        int reply;
        if(Build.VERSION.SDK_INT>=26) {
            if(request==null)request=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setWillPauseWhenDucked(true).setOnAudioFocusChangeListener(listener).build();
            reply=manager.requestAudioFocus(request);
        } else reply=manager.requestAudioFocus(listener,AudioManager.STREAM_MUSIC,AudioManager.AUDIOFOCUS_GAIN);
        focused=requested=reply==AudioManager.AUDIOFOCUS_REQUEST_GRANTED;
    }
    @SuppressWarnings("deprecation")
    private void releaseFocus() {
        if(requested) {
            if(Build.VERSION.SDK_INT>=26) manager.abandonAudioFocusRequest(request);
            else manager.abandonAudioFocus(listener);
        }
        requested=focused=false;
    }
    void scene(int scene) {
        if(intensity==scene)return;
        intensity=scene; mix();
    }
    private void mix() {
        float lead=intensity==WAIT?.28f:intensity==END?.21f:intensity==REST?.66f:.55f;
        float beat=intensity==BATTLE?.41f:intensity==CHIEF?.61f:0;
        score.mix(focused && awake && music>0 && !closed,lead*musicGain,beat*musicGain);
    }
    boolean audible() { return awake && focused && effects>0 && !closed; }
    void play(int id) {
        if(!audible() || ids[id]==0)return;
        float level=(id>=SUPPORT?.49f:.60f)*effectsGain;
        pool.play(ids[id],level,level,1,0,id==TAP?.982f+variation.nextFloat()*.036f:1f);
    }
    void field(int type,float x) {
        if(type>=Battle.Effect.FIREBIRD && type<=Battle.Effect.BEAT) {
            int pick=type==Battle.Effect.FIREBIRD?SUPPORT+3:type==Battle.Effect.GUST?SUPPORT+1:
                    type==Battle.Effect.MIRROR?SKILL+Battle.FROST:type==Battle.Effect.ROOT?CLASH:SKILL+Battle.DRUMMER;
            spatial(pick,x,.16f,0,1.25f+variation.nextFloat()*.08f);
            return;
        }
        int id=(type==0||type==6)?BOW:type==1?STONE:
                type==Battle.Effect.SPARK || type==Battle.Effect.THUNDERBOLT ? THUNDER:CLASH;
        spatial(id,x,.22f+variation.nextFloat()*.045f,0,.94f+variation.nextFloat()*.12f);
    }
    void talent(int hero,float x) {
        int cue=hero==Battle.LOTUS?SKILL+Battle.FROST:hero==Battle.LANTERN?THUNDER:SKILL+hero;
        spatial(cue,x,.39f,1,hero==Battle.LOTUS?1.19f:hero==Battle.LANTERN?.78f:1);
    }
    void signal(Battle.Signal signal,float x) {
        play(SIGNAL);
        if(signal==Battle.Signal.BEACON)return;
        int id=signal==Battle.Signal.BIRD?SUPPORT+3:signal==Battle.Signal.TIGER?SKILL:
                signal==Battle.Signal.DRAGON?SUPPORT+2:SKILL+Battle.WARDEN;
        spatial(id,x,.37f,1,signal==Battle.Signal.TIGER?1.13f:.86f);
    }
    private void spatial(int id,float x,float volume,int priority,float rate) {
        if(!audible() || ids[id]==0)return;
        float pan=Math.min(1,Math.max(0,x/960f));
        float level=effectsGain*volume;
        pool.play(ids[id],level*(1-.45f*pan),level*(.55f+.45f*pan),priority,0,rate);
    }
    void wake() { awake=true; obtainFocus(); mix(); }
    void pause() {
        awake=false;
        pool.autoPause(); // Only short one-shots, never replay stale impacts after returning.
        mix(); releaseFocus();
    }
    void close() { closed=true; releaseFocus(); score.shutdown(); pool.release(); }
}
