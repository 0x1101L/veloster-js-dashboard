"""☆ button: one or two presses, phone projection, and giving the stock function back."""
from pathlib import Path
import subprocess
import tempfile
import unittest
from test_quick_entry_runtime import java_tools

ROOT = Path(__file__).resolve().parents[1]
STUBS = {
'android/content/SharedPreferences.java': 'package android.content;public interface SharedPreferences{int getInt(String k,int d);String getString(String k,String d);Editor edit();interface Editor{Editor putInt(String k,int v);Editor putString(String k,String v);boolean commit();}}',
'android/content/Context.java': '''package android.content;import java.util.*;public class Context{
 public static final List<String> log=new ArrayList<String>();public static final Map<String,Object> data=new HashMap<String,Object>();
 public Context getApplicationContext(){return this;}public void startActivity(Intent i){log.add("open "+i.target.getSimpleName());}public void sendBroadcast(Intent i){log.add(i.getAction());}
 public SharedPreferences getSharedPreferences(String n,int m){return new Prefs();}
 static class Prefs implements SharedPreferences,SharedPreferences.Editor{public int getInt(String k,int d){return data.containsKey(k)?(Integer)data.get(k):d;}public String getString(String k,String d){return data.containsKey(k)?(String)data.get(k):d;}
 public SharedPreferences.Editor edit(){return this;}public SharedPreferences.Editor putInt(String k,int v){data.put(k,v);return this;}public SharedPreferences.Editor putString(String k,String v){data.put(k,v);return this;}public boolean commit(){return true;}}}''',
'android/content/Intent.java': 'package android.content;public class Intent{public static final int FLAG_ACTIVITY_NEW_TASK=1,FLAG_ACTIVITY_SINGLE_TOP=2,FLAG_RECEIVER_FOREGROUND=4;String action;Class<?> target;public Intent(String a){action=a;}public Intent(Context c,Class<?> t){target=t;}public String getAction(){return action;}public Intent addFlags(int f){return this;}}',
'android/content/BroadcastReceiver.java': 'package android.content;public abstract class BroadcastReceiver{public abstract void onReceive(Context c,Intent i);}',
'android/os/Looper.java': 'package android.os;public class Looper{public static Looper getMainLooper(){return null;}}',
'android/os/Handler.java': 'package android.os;public class Handler{public static Runnable posted;public Handler(Looper l){}public boolean postDelayed(Runnable r,long ms){posted=r;return true;}public void removeCallbacks(Runnable r){if(posted==r)posted=null;}}',
'android/util/Log.java': 'package android.util;public class Log{public static int i(String t,String m){return 0;}public static int w(String t,String m,Throwable e){return 0;}}',
'android/widget/Toast.java': 'package android.widget;import android.content.Context;public class Toast{public static final int LENGTH_SHORT=0;public static Toast makeText(Context c,CharSequence s,int d){Context.log.add("toast");return new Toast();}public void show(){}}',
'com/hkmc/mode/ModeManager.java': '''package com.hkmc.mode;public class ModeManager{public static String key="com.mobis.intent.action.CONNECTIVITY_SHORTCUT";public static int[] modes={};public static boolean works=true,present=true;
 public ModeManager(android.content.Context c){if(!present)throw new IllegalArgumentException("service");}public String getCustomKey(){return key;}public boolean setCustomKey(String a){if(works)key=a;return works;}public int[] getAvailableMediaModes(){return modes;}}''',
'com/veloster/i18n/LanguageSettings.java': 'package com.veloster.i18n;public class LanguageSettings{public static void init(android.content.Context c){}}',
'com/veloster/i18n/UiText.java': 'package com.veloster.i18n;public class UiText{public static String t(String s){return s;}}',
'com/veloster/dashboard/DashboardActivity.java': 'package com.veloster.dashboard;public class DashboardActivity{}',
'com/veloster/dashboard/view/DashboardView.java': 'package com.veloster.dashboard.view;public class DashboardView{public interface ShortcutKeySetting{int presses();String label();boolean choose(int presses);}}',
'com/veloster/dashboard/Harness.java': '''package com.veloster.dashboard;import android.content.*;import android.os.Handler;import com.hkmc.mode.ModeManager;import com.veloster.dashboard.view.DashboardView;
public class Harness{static Context c=new Context();static void ok(boolean b,String m){if(!b)throw new AssertionError(m+" "+Context.log+" "+ModeManager.key);}
 static void press(){new ShortcutKeyReceiver().onReceive(c,new Intent(ShortcutKeyBinding.ACTION));}static void wait_(){Runnable r=Handler.posted;Handler.posted=null;if(r!=null)r.run();}
 static void only(String s){ok(Context.log.size()==1&&Context.log.get(0).equals(s),s);Context.log.clear();}
 public static void main(String[] a){
  String phone=ModeManager.key,open="open DashboardActivity";DashboardView.ShortcutKeySetting s=ShortcutKeyBinding.open(c);
  ok(s.presses()==0&&s.label().contains("폰 프로젝션"),"stock "+s.label());
  ok(s.choose(1)&&s.presses()==1&&ModeManager.key.equals("com.veloster.dashboard.action.SHORTCUT_KEY"),"single");press();only(open);
  ok(s.choose(2)&&s.presses()==2,"double");
  press();ok(Context.log.isEmpty(),"waits");press();wait_();only(open);
  press();wait_();only("toast");
  ModeManager.modes=new int[]{1,0x73};press();wait_();only("com.hkmc.intent.action.DIPO_CUSTOM_SHORTCUT");
  ModeManager.modes=new int[]{0x73,0x74};press();wait_();only("com.hkmc.intent.action.GPM_CUSTOM_SHORTCUT");
  press();wait_();Context.log.clear();press();press();wait_();only(open);
  new ShortcutKeyReceiver().onReceive(c,new Intent("other"));ok(Context.log.isEmpty()&&Handler.posted==null,"other action");
  ok(s.choose(0)&&s.presses()==0&&ModeManager.key.equals(phone),"stock function is back");
  s.choose(1);ModeManager.key="gohome";ok(s.presses()==0,"driver chose another function");ok(s.choose(0)&&ModeManager.key.equals("gohome"),"left alone");ok(s.choose(2)&&s.choose(0)&&ModeManager.key.equals("gohome"),"the newer stock function comes back");
  ModeManager.works=false;ok(!s.choose(1)&&s.presses()==0,"refused");
  ModeManager.present=false;ok(ShortcutKeyBinding.open(c)==null,"no service, no row");
 }}''',
}


class ShortcutKeyTest(unittest.TestCase):
    def test_presses_and_restore(self):
        java, javac = java_tools()
        with tempfile.TemporaryDirectory() as folder:
            root = Path(folder)
            for name, source in STUBS.items():
                path = root / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(source, encoding='utf-8')
            built = subprocess.run([javac, '-encoding', 'UTF-8', '-d', str(root), *map(str, root.rglob('*.java')),
                                    *[str(ROOT / 'app/src/main/java/com/veloster/dashboard' / (name + '.java')) for name in ('ShortcutKeyReceiver', 'ShortcutKeyBinding')]], capture_output=True, text=True)
            self.assertEqual(built.returncode, 0, built.stderr)
            run = subprocess.run([java, '-cp', str(root), 'com.veloster.dashboard.Harness'], capture_output=True, text=True)
            self.assertEqual(run.returncode, 0, run.stderr)


if __name__ == '__main__':
    unittest.main()
