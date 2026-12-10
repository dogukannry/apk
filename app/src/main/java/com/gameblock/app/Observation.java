package com.gameblock.app;
import android.content.SharedPreferences;
import android.os.SystemClock;
import java.util.Set;
final class Observation {
    private static final long LIMIT=600000L;
    private static final String START="obs_start",END="obs_end",PKG="obs_pkg",LOG="obs_log",LAST="obs_last";
    static void start(SharedPreferences p,String pkg){p.edit().putLong(START,SystemClock.elapsedRealtime()).putLong(END,0).putString(PKG,pkg).putString(LOG,"").putString(LAST,"").apply();}
    static boolean active(SharedPreferences p){long start=p.getLong(START,0),now=SystemClock.elapsedRealtime();return start>0&&now>=start&&now-start<LIMIT&&p.getLong(END,0)==0;}
    static boolean matches(SharedPreferences p,String pkg){return pkg.equals(p.getString(PKG,""));}
    static void record(SharedPreferences p,Set<String> visible){
        if(!active(p))return;
        String current=android.text.TextUtils.join(", ",visible),last=p.getString(LAST,"");
        if(current.equals(last))return;
        String log=p.getString(LOG,"");
        if(log.length()>8000)return;
        long elapsed=(SystemClock.elapsedRealtime()-p.getLong(START,0))/1000;
        if(!current.isEmpty())log+=elapsed+" sn: "+current+" görünür\n";
        else if(!last.isEmpty())log+=elapsed+" sn: Düğme artık görünmüyor\n";
        p.edit().putString(LOG,log).putString(LAST,current).apply();
    }
    static void stop(SharedPreferences p){long start=p.getLong(START,0);if(start>0&&p.getLong(END,0)==0)p.edit().putLong(END,Math.min(SystemClock.elapsedRealtime(),start+LIMIT)).apply();}
    static String report(SharedPreferences p,String reward){long start=p.getLong(START,0);if(start==0)return "Henüz gözlem başlatılmadı.";
        long duration=Math.max(0,(p.getLong(END,start)-start)/1000);
        String log=p.getString(LOG,"");
        return "GameBlock v0.3 - Gözlem\nOyun: "+p.getString(PKG,"")+"\nOturum: "+duration+" sn\nÖdül (kullanıcı beyanı): "+reward+"\n\n"+(log.isEmpty()?"Etiketli reklam düğmesi algılanmadı.":log)+"\nZamanlar gözlem başlangıcına göredir, reklam başlangıcına değil. Oyun içi çizilen veya etiketsiz düğmeler görünmeyebilir.";
    }
    static void clear(SharedPreferences p){p.edit().remove(START).remove(END).remove(PKG).remove(LOG).remove(LAST).apply();}
}