package kr.sanseong.game;

import android.content.res.AssetManager;
import android.media.*;
import android.os.Process;
import android.util.Log;
import java.io.*;

/** Mix both stems on one sample clock. Menu navigation never restarts the tune. */
final class Score extends Thread {
    private static final int RATE=22050, CHUNK=512;
    private final AssetManager assets;
    private volatile boolean closed, playing;
    private volatile float melody, rhythm;

    Score(AssetManager assets) {
        super("SanseongScore");
        this.assets=assets;
    }
    synchronized void mix(boolean active, float lead, float beat) {
        melody=lead; rhythm=beat;
        if(playing==active || closed) return;
        playing=active;
        if (active && getState()==State.NEW) start();
        notifyAll();
    }
    synchronized void shutdown() {
        closed=true; notifyAll();
    }
    private short[] pcm(String name) throws IOException {
        String file="audio/"+name+".pcm";
        int bytes;
        try(android.content.res.AssetFileDescriptor fd=assets.openFd(file)) {
            bytes=(int)fd.getLength();
        }
        if(bytes<=0 || (bytes&1)!=0) throw new IOException("Invalid "+file);
        short[] samples=new short[bytes/2];
        try(InputStream in=assets.open(file,AssetManager.ACCESS_STREAMING)) {
            byte[] block=new byte[8192];
            DataInputStream stream=new DataInputStream(in);
            for(int offset=0;offset<bytes;) {
                int n=Math.min(bytes-offset,block.length);
                stream.readFully(block,0,n);
                for(int i=0;i<n;i+=2) samples[(offset+i)/2]=(short)((block[i]&255)|(block[i+1]<<8));
                offset+=n;
            }
        }
        return samples;
    }
    @Override public void run() {
        AudioTrack track=null;
        try {
            short[] tune=pcm("ridge"), pulse=pcm("marching"), output=new short[CHUNK];
            if(tune.length%pulse.length!=0) throw new IOException("Mismatched bars");
            int channels=AudioFormat.CHANNEL_OUT_MONO, format=AudioFormat.ENCODING_PCM_16BIT;
            int minimum=AudioTrack.getMinBufferSize(RATE,channels,format);
            if(minimum<=0 || closed) return;
            track=new AudioTrack.Builder()
                    .setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(RATE).setEncoding(format)
                            .setChannelMask(channels).build())
                    .setBufferSizeInBytes(Math.max(minimum*2,CHUNK*6))
                    .setTransferMode(AudioTrack.MODE_STREAM).build();
            Process.setThreadPriority(Process.THREAD_PRIORITY_AUDIO);
            int cursor=0, tick=0;
            float a=0, b=0;
            boolean started=false;
            while(!closed) {
                if(!playing) {
                    if(started) { track.pause(); track.flush(); started=false; }
                    a=b=0;
                    synchronized(this) { while(!playing && !closed) wait(); }
                    continue;
                }
                if(!started) { track.play(); started=true; }
                final float targetA=melody, targetB=rhythm;
                for(int i=0;i<CHUNK;i++) {
                    a+=(targetA-a)*.00063f;
                    b+=(targetB-b)*.00042f;
                    float val=a*tune[cursor]+b*pulse[tick];
                    output[i]=(short)Math.max(-32767,Math.min(32767,Math.round(val)));
                    if(++cursor==tune.length)cursor=0;
                    if(++tick==pulse.length)tick=0;
                }
                for(int sent=0;sent<CHUNK && !closed && playing;) {
                    int n=track.write(output,sent,CHUNK-sent,AudioTrack.WRITE_BLOCKING);
                    if(n<=0)throw new IOException("AudioTrack write "+n);
                    sent+=n;
                }
            }
        } catch(InterruptedException e) {
            interrupt();
        } catch(IOException|RuntimeException e) {
            Log.w("SanseongAudio","Score unavailable",e);
        } finally {
            if(track!=null) track.release();
        }
    }
}
