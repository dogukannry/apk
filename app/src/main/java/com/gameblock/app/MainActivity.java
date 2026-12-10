package com.gameblock.app;
import android.app.*;
import android.content.*;
import android.content.pm.*;
import android.graphics.Color;
import android.net.VpnService;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.util.*;
public class MainActivity extends Activity {
    private static final int VPN_REQUEST = 42;
    private final Set<String> selected = new HashSet<>();
    private boolean all;
    private TextView state, info;
    private Button start, stop, pick;
    private Switch mode, skip;
    private TextView skipState;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable refresh = new Runnable() { public void run() { update(); handler.postDelayed(this, 1000); } };
    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        all = getPreferences(0).getBoolean("all", true);
        selected.addAll(getPreferences(0).getStringSet("apps", Collections.emptySet()));
        ScrollView scroll = new ScrollView(this);
        LinearLayout root = new LinearLayout(this); root.setOrientation(1); root.setPadding(dp(24),dp(40),dp(24),dp(24)); root.setBackgroundColor(0xff101923); scroll.addView(root); setContentView(scroll);
        root.addView(label("GameBlock",32));
        root.addView(label("Oyunlar için DNS reklam filtresi",16));
        state=label("",24); root.addView(state);
        info=label("",15); root.addView(info);
        mode = new Switch(this); mode.setText("Tüm uygulamalarda filtrele"); mode.setTextColor(Color.WHITE); mode.setChecked(all); root.addView(mode);
        pick=button("Oyun / uygulama seç",root); pick.setOnClickListener(v -> choose());
        mode.setOnCheckedChangeListener((v, checked) -> { all=checked; save(); update(); });
        start=button("KORUMAYI BAŞLAT",root); start.setOnClickListener(v -> request());
        stop=button("KORUMAYI DURDUR",root); stop.setOnClickListener(v -> stopService(new Intent(this,DnsVpnService.class)));
        root.addView(label("Gözlem modu",22));
        root.addView(label("Tek bir oyun seç, gözlemi başlat, oyunda reklamı normal izle. Yalnızca açıkça reklam atlama/kapatma olarak etiketlenen görünür düğmelerin zamanları kaydedilir. Ödül onayları ve ağ paketleri toplanmaz. Gözlem en fazla 10 dakika sürer.",15));
        Button observe=button("OYUN SEÇ VE GÖZLEMİ BAŞLAT",root); observe.setOnClickListener(v->chooseObservation());
        Button report=button("GÖZLEMİ BİTİR / RAPORU GÖR",root); report.setOnClickListener(v->showObservation());
        root.addView(label("Akıllı reklam asistanı",22));
        skip=new Switch(this); skip.setText("Geçerli reklam atlama düğmesine otomatik bas"); skip.setTextColor(Color.WHITE); skip.setChecked(getPreferences(0).getBoolean("skip",false)); root.addView(skip);
        skip.setOnCheckedChangeListener((v,checked)->{getPreferences(0).edit().putBoolean("skip",checked).apply(); update();});
        skipState=label("",15); root.addView(skipState);
        Button settings=button("ERİŞİLEBİLİRLİK İZNİ",root); settings.setOnClickListener(v->{
            new AlertDialog.Builder(this).setTitle("Reklam asistanı izni").setMessage("Yalnızca seçtiğiniz uygulamalarda görünür reklam atlama/kapatma düğmelerini algılar ve bunlara basar. Ekran içeriği cihaz dışına gönderilmez. Ödül doğrulaması değiştirilmez. İzin vermek için Android ayarlarında GameBlock reklam asistanını etkinleştirin.").setPositiveButton("Ayarları aç",(d,w)->startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS))).setNegativeButton("İptal",null).show();
        });
        root.addView(label("Asistan yalnızca seçilen oyunlarda çalışır. Ödüllü reklam için DNS korumasını durdurabilirsiniz. Reklamın geçerli atlama düğmesi varsa süre dolmadan basabilir; ödül garantisi yoktur. Görünmeyen veya etiketsiz düğmeler kullanılmaz.",15));
        root.addView(label("Root gerekmez. DNS sorguları AdGuard'ın filtreli DNS sunucularına şifrelenmeden gönderilir. Diğer trafik VPN üzerinden taşınmaz. Ayar değişiklikleri için korumayı durdurup tekrar başlat. Bazı reklamlar veya ödüllü reklamlar çalışmayabilir. Başka VPN ile aynı anda kullanılamaz.",15));
        update();
    }
    private void chooseObservation(){
        if(!AdSkipService.connected){Toast.makeText(this,"Önce erişilebilirlik iznini aç",Toast.LENGTH_LONG).show();return;}
        Intent i=new Intent(Intent.ACTION_MAIN);i.addCategory(Intent.CATEGORY_LAUNCHER);
        PackageManager pm=getPackageManager();Map<String,String> apps=new HashMap<>();
        for(ResolveInfo r:pm.queryIntentActivities(i,0))if(!r.activityInfo.packageName.equals(getPackageName()))apps.put(r.activityInfo.packageName,r.loadLabel(pm).toString());
        List<String> ids=new ArrayList<>(apps.keySet());ids.sort(Comparator.comparing(x->apps.get(x).toLowerCase(Locale.ROOT)));
        String[] names=new String[ids.size()];for(int n=0;n<ids.size();n++)names[n]=apps.get(ids.get(n));
        new AlertDialog.Builder(this).setTitle("Gözlemlenecek oyun").setItems(names,(d,n)->{
            String pkg=ids.get(n);Intent launch=pm.getLaunchIntentForPackage(pkg);
            if(launch==null){Toast.makeText(this,"Oyun açılamadı",Toast.LENGTH_SHORT).show();return;}
            stopService(new Intent(this,DnsVpnService.class));skip.setChecked(false);
            Observation.start(getPreferences(0),pkg);
            startActivity(launch);
        }).setNegativeButton("İptal",null).show();
    }
    private void showObservation(){
        Observation.stop(getPreferences(0));
        new AlertDialog.Builder(this).setTitle("Gözlem sonucu").setMessage("Reklamı normal izledikten sonra ödülü aldın mı? Bu bilgi yalnızca senin gözlemin olarak rapora eklenir.").setPositiveButton("Evet",(d,w)->reportObservation("Evet")).setNegativeButton("Hayır",(d,w)->reportObservation("Hayır")).setNeutralButton("Belirtme",(d,w)->reportObservation("Belirtilmedi")).show();
    }
    private void reportObservation(String reward){
        String report=Observation.report(getPreferences(0),reward);
        new AlertDialog.Builder(this).setTitle("Reklam gözlem raporu").setMessage(report).setPositiveButton("Kopyala",(d,w)->{
            android.content.ClipboardManager cm=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("GameBlock gözlemi",report));
            Toast.makeText(this,"Rapor kopyalandı",Toast.LENGTH_SHORT).show();
        }).setNeutralButton("Sil",(d,w)->Observation.clear(getPreferences(0))).setNegativeButton("Kapat",null).show();
    }
    private int dp(int n) { return (int)(n*getResources().getDisplayMetrics().density+.5f); }
    private TextView label(String s,int size) { TextView t=new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(Color.WHITE); t.setPadding(0,dp(12),0,dp(12)); return t; }
    private Button button(String s,LinearLayout r) { Button b=new Button(this); b.setText(s); r.addView(b,new LinearLayout.LayoutParams(-1,-2)); return b; }
    private void save() { getPreferences(0).edit().putBoolean("all",all).putStringSet("apps",new HashSet<>(selected)).apply(); }
    private void choose() {
        Intent i=new Intent(Intent.ACTION_MAIN); i.addCategory(Intent.CATEGORY_LAUNCHER);
        PackageManager pm=getPackageManager(); Map<String,String> apps=new HashMap<>();
        for(ResolveInfo r:pm.queryIntentActivities(i,0)) if(!r.activityInfo.packageName.equals(getPackageName())) apps.put(r.activityInfo.packageName,r.loadLabel(pm).toString());
        List<String> ids=new ArrayList<>(apps.keySet()); ids.sort(Comparator.comparing(x->apps.get(x).toLowerCase(Locale.ROOT)));
        String[] names=new String[ids.size()]; boolean[] checked=new boolean[ids.size()]; Set<String> pending=new HashSet<>();
        for(int n=0;n<ids.size();n++){ names[n]=apps.get(ids.get(n))+"\n"+ids.get(n); checked[n]=selected.contains(ids.get(n)); if(checked[n])pending.add(ids.get(n)); }
        new AlertDialog.Builder(this).setTitle("Filtrelenecek uygulamalar").setMultiChoiceItems(names,checked,(d,n,c)->{if(c)pending.add(ids.get(n));else pending.remove(ids.get(n));}).setPositiveButton("Kaydet",(d,w)->{selected.clear();selected.addAll(pending);save();update();}).setNegativeButton("İptal",null).show();
    }
    private void request(){ if(!all&&selected.isEmpty()){Toast.makeText(this,"Önce uygulama seç",Toast.LENGTH_SHORT).show();return;} Intent i=VpnService.prepare(this); if(i!=null)startActivityForResult(i,VPN_REQUEST);else launch(); }
    @Override protected void onActivityResult(int r,int c,Intent data){super.onActivityResult(r,c,data);if(r==VPN_REQUEST&&c==RESULT_OK)launch();}
    private void launch(){Intent i=new Intent(this,DnsVpnService.class);i.putExtra("all",all);i.putStringArrayListExtra("apps",new ArrayList<>(selected));startForegroundService(i);}
    private void update(){boolean active=DnsVpnService.active;state.setText(active?"Koruma aktif":"Koruma kapalı");state.setTextColor(active?0xff69e6ad:0xffcbd5e1);info.setText((all?"Tüm uygulamalar":selected.size()+" uygulama seçildi")+"\nDNS yanıtı: "+DnsVpnService.answered.get()+"\nZaman aşımı/hata: "+DnsVpnService.failed.get()+(DnsVpnService.error.isEmpty()?"":"\n"+DnsVpnService.error));mode.setEnabled(!active);pick.setEnabled(!active);start.setEnabled(!active);stop.setEnabled(active); if(skipState!=null)skipState.setText("Asistan: "+(AdSkipService.connected && skip.isChecked()?"Etkin":"Kapalı")+"\nSeçili uygulama: "+selected.size()+"\nOtomatik atlama: "+AdSkipService.clicks.get());}
    @Override protected void onResume(){super.onResume();handler.post(refresh);}
    @Override protected void onPause(){handler.removeCallbacks(refresh);super.onPause();}
}