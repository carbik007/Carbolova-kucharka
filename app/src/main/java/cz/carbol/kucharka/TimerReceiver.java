package cz.carbol.kucharka;
import android.content.*;
import org.json.*;
public class TimerReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c,Intent i){
        String id=i.getStringExtra("id");if(id==null)return;
        if(!KitchenTimers.finish(c,id)){JSONObject t=KitchenTimers.find(KitchenTimers.read(c),id);if(t!=null&&"running".equals(t.optString("state")))KitchenTimers.schedule(c,t);}
    }
}
