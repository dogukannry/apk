package com.gameblock.app;
import android.accessibilityservice.AccessibilityService;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

public class AdSkipService extends AccessibilityService {
    public static volatile boolean connected=false;
    public static final AtomicLong clicks=new AtomicLong();
    private long lastClick=0;
    private static final Set<String> LABELS=new HashSet<>(Arrays.asList(
        "skip ad","skip ads","skip advertisement","close ad","close advertisement",
        "reklamı atla","reklamları atla","reklamı geç","reklamı kapat",
        "skip video ad","close video ad"));
    @Override protected void onServiceConnected(){super.onServiceConnected();connected=true;}
    @Override public void onAccessibilityEvent(AccessibilityEvent event){
        if(event==null || event.getPackageName()==null)return;
        SharedPreferences prefs=getSharedPreferences("MainActivity",MODE_PRIVATE);
        if(Observation.active(prefs)){
            String pkg=event.getPackageName().toString();
            if(Observation.matches(prefs,pkg)){
                AccessibilityNodeInfo root=getRootInActiveWindow();
                if(root!=null){try{
                    if(root.getPackageName()!=null && pkg.contentEquals(root.getPackageName())){
                        Set<String> visible=new TreeSet<>();
                        observe(root,pkg,0,new int[]{0},visible);
                        Observation.record(prefs,visible);
                    }
                }finally{root.recycle();}}
            }
            return;
        }
        if(!prefs.getBoolean("skip",false))return;
        String pkg=event.getPackageName().toString();
        if(!prefs.getStringSet("apps",Collections.emptySet()).contains(pkg))return;
        if(SystemClock.elapsedRealtime()-lastClick<2000)return;
        AccessibilityNodeInfo root=getRootInActiveWindow();
        if(root==null)return;
        try{
            if(root.getPackageName()==null || !pkg.contentEquals(root.getPackageName()))return;
            if(scan(root,pkg,0,new int[]{0})){lastClick=SystemClock.elapsedRealtime();clicks.incrementAndGet();}
        }finally{root.recycle();}
    }
    private void observe(AccessibilityNodeInfo node,String pkg,int depth,int[] count,Set<String> visible){
        if(depth>25||++count[0]>450||node.getPackageName()==null||!pkg.contentEquals(node.getPackageName()))return;
        if(node.isVisibleToUser()&&node.isEnabled()&&(known(node.getText())||known(node.getContentDescription()))){
            boolean clickable=node.isClickable();
            if(!clickable){AccessibilityNodeInfo parent=node.getParent();if(parent!=null){try{clickable=parent.isVisibleToUser()&&parent.isEnabled()&&parent.isClickable()&&parent.getPackageName()!=null&&pkg.contentEquals(parent.getPackageName());}finally{parent.recycle();}}}
            if(clickable){CharSequence value=known(node.getText())?node.getText():node.getContentDescription();String v=value.toString().toLowerCase(Locale.ROOT);visible.add(v.contains("close")||v.contains("kapat")?"Kapatma düğmesi":"Atlama düğmesi");}
        }
        for(int i=0;i<node.getChildCount();i++){AccessibilityNodeInfo child=node.getChild(i);if(child!=null){try{observe(child,pkg,depth+1,count,visible);}finally{child.recycle();}}}
    }
    private static boolean known(CharSequence value){
        return value!=null && LABELS.contains(value.toString().trim().toLowerCase(Locale.forLanguageTag("tr")).replace('ı','i').replace("reklami","reklamı"))
            || value!=null && LABELS.contains(value.toString().trim().toLowerCase(Locale.ROOT));
    }
    private boolean scan(AccessibilityNodeInfo node,String pkg,int depth,int[] visited){
        if(depth>25 || ++visited[0]>450 || node.getPackageName()==null || !pkg.contentEquals(node.getPackageName()))return false;
        if(node.isVisibleToUser() && node.isEnabled() && (known(node.getText())||known(node.getContentDescription()))){
            if(node.isClickable() && node.performAction(AccessibilityNodeInfo.ACTION_CLICK))return true;
            AccessibilityNodeInfo parent=node.getParent();
            if(parent!=null){try{
                if(parent.getPackageName()!=null && pkg.contentEquals(parent.getPackageName()) && parent.isVisibleToUser() && parent.isEnabled() && parent.isClickable()
                  && (known(parent.getText())||known(parent.getContentDescription())||parent.getChildCount()==1)
                  && parent.performAction(AccessibilityNodeInfo.ACTION_CLICK))return true;
            }finally{parent.recycle();}}
        }
        for(int i=0;i<node.getChildCount();i++){
            AccessibilityNodeInfo child=node.getChild(i);
            if(child!=null){try{if(scan(child,pkg,depth+1,visited))return true;}finally{child.recycle();}}
        }
        return false;
    }
    @Override public void onInterrupt(){}
    @Override public boolean onUnbind(android.content.Intent intent){connected=false;return super.onUnbind(intent);}
    @Override public void onDestroy(){connected=false;super.onDestroy();}
}