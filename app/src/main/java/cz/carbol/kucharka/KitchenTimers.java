package cz.carbol.kucharka;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import org.json.*;
import java.util.UUID;

final class KitchenTimers {
    static final String CHANNEL="kitchen_timers", PREF="kitchen_timers";
    static final String[] SOUND_NAMES={"Budík telefonu","Oznámení telefonu","Vyzvánění telefonu"};
    static int soundIndex(int index){return index>=0&&index<SOUND_NAMES.length?index:0;}
    static int defaultSound(Context c){return soundIndex(c.getSharedPreferences(PREF,0).getInt("defaultSound",0));}
    static void setDefaultSound(Context c,int index){c.getSharedPreferences(PREF,0).edit().putInt("defaultSound",soundIndex(index)).apply();}
    static Uri soundUri(int index){
        switch(soundIndex(index)){
            case 1:return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            case 2:return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            default:return RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        }
    }
    static String channelId(int index){return soundIndex(index)==0?CHANNEL:CHANNEL+"_sound_"+soundIndex(index);}

    static JSONArray read(Context c){
        try{return new JSONArray(c.getSharedPreferences(PREF,0).getString("items","[]"));}catch(Exception e){return new JSONArray();}
    }
    static void save(Context c,JSONArray a){c.getSharedPreferences(PREF,0).edit().putString("items",a.toString()).commit();}
    static JSONObject find(JSONArray a,String id){for(int i=0;i<a.length();i++){JSONObject t=a.optJSONObject(i);if(t!=null&&id.equals(t.optString("id")))return t;}return null;}
    static PendingIntent pending(Context c,String id){
        Intent i=new Intent(c,TimerReceiver.class).setData(Uri.parse("carboltimer://alarm/"+id)).putExtra("id",id);
        return PendingIntent.getBroadcast(c,0,i,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
    }
    static AlarmManager manager(Context c){return (AlarmManager)c.getSystemService(Context.ALARM_SERVICE);}
    static boolean exact(Context c){return Build.VERSION.SDK_INT<31||manager(c).canScheduleExactAlarms();}
    static void schedule(Context c,JSONObject t){
        if(!"running".equals(t.optString("state")))return;
        PendingIntent p=pending(c,t.optString("id"));long deadline=t.optLong("deadline");
        try{if(exact(c))manager(c).setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,deadline,p);else manager(c).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,deadline,p);}
        catch(SecurityException e){manager(c).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,deadline,p);}
    }
    static String add(Context c,String name,long length,int sound){
        JSONArray a=read(c);JSONObject t=new JSONObject();String id=UUID.randomUUID().toString();
        try{t.put("id",id);t.put("name",name);t.put("duration",length);t.put("deadline",System.currentTimeMillis()+length);t.put("state","running");t.put("sound",soundIndex(sound));a.put(t);save(c,a);schedule(c,t);}catch(JSONException e){throw new IllegalStateException(e);}
        return id;
    }
    static void pause(Context c,String id){
        JSONArray a=read(c);JSONObject t=find(a,id);if(t==null||!"running".equals(t.optString("state")))return;
        long remaining=t.optLong("deadline")-System.currentTimeMillis();if(remaining<=0){finish(c,id);return;}
        try{t.put("remaining",remaining);t.put("state","paused");save(c,a);manager(c).cancel(pending(c,id));}catch(JSONException ignored){}
    }
    static void resume(Context c,String id){
        JSONArray a=read(c);JSONObject t=find(a,id);if(t==null||!"paused".equals(t.optString("state")))return;
        try{t.put("deadline",System.currentTimeMillis()+t.optLong("remaining"));t.put("state","running");save(c,a);schedule(c,t);}catch(JSONException ignored){}
    }
    static void remove(Context c,String id){
        JSONArray a=read(c);for(int i=0;i<a.length();i++){JSONObject t=a.optJSONObject(i);if(t!=null&&id.equals(t.optString("id"))){a.remove(i);break;}}
        save(c,a);manager(c).cancel(pending(c,id));
        ((NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE)).cancel(id,1);
    }
    static long remaining(JSONObject t,long now){return "running".equals(t.optString("state"))?Math.max(0,t.optLong("deadline")-now):"paused".equals(t.optString("state"))?t.optLong("remaining"):0;}
    static boolean finish(Context c,String id){
        JSONArray a=read(c);JSONObject t=find(a,id);
        if(t==null||!"running".equals(t.optString("state"))||t.optLong("deadline")>System.currentTimeMillis())return false;
        try{t.put("state","done");save(c,a);manager(c).cancel(pending(c,id));notifyDone(c,id,t.optString("name"),soundIndex(t.optInt("sound",0)));return true;}catch(JSONException e){return false;}
    }
    static void channel(Context c){
        NotificationManager nm=(NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE);
        for(int i=0;i<SOUND_NAMES.length;i++){
            // Separate stable channels: Android does not permit changing a channel's sound after creation.
            NotificationChannel ch=new NotificationChannel(channelId(i),"Minutky – "+SOUND_NAMES[i],NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("Upozornění na dokončení kuchyňských časovačů");
            ch.setSound(soundUri(i),new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
            ch.enableVibration(true);nm.createNotificationChannel(ch);
        }
    }
    static boolean notifications(Context c){return ((NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE)).areNotificationsEnabled()&&(Build.VERSION.SDK_INT<33||c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED);}
    static void notifyDone(Context c,String id,String name,int sound){
        if(!notifications(c))return;
        channel(c);
        Intent open=new Intent(c,MainActivity.class).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("openTimers",true);
        PendingIntent tap=PendingIntent.getActivity(c,id.hashCode(),open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification n=new Notification.Builder(c,channelId(sound)).setSmallIcon(android.R.drawable.ic_lock_idle_alarm).setContentTitle("Minutka vypršela").setContentText(name).setCategory(Notification.CATEGORY_ALARM).setAutoCancel(true).setContentIntent(tap).build();
        ((NotificationManager)c.getSystemService(Context.NOTIFICATION_SERVICE)).notify(id,1,n);
    }
}
