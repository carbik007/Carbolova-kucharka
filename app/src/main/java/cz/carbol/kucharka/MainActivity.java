package cz.carbol.kucharka;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
import android.speech.*;
import android.content.pm.PackageManager;
import android.text.*;
import android.view.*;
import android.widget.*;
import androidx.core.content.FileProvider;
import com.google.mlkit.vision.common.InputImage;
import com.google.mlkit.vision.text.TextRecognition;
import com.google.mlkit.vision.text.latin.TextRecognizerOptions;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.*;
import java.util.zip.*;

public class MainActivity extends Activity {
    // Palettes: surface, primary, accent, ink, soft accent, muted text.
    static final int[][] PALETTES={
        {0xfff8f5ec,0xff344d38,0xffa66035,0xff24342b,0xffe6ebdf,0xff59665b},
        {0xfff8f1e8,0xff773537,0xff946322,0xff39272a,0xffefdfda,0xff6d5050},
        {0xffedf2f6,0xff274968,0xff296e77,0xff253746,0xffdce7f0,0xff485c70}
    };
    static final String[] PALETTE_NAMES={"Klasická zelená","Vínová a krémová","Modrá a světle šedá"};
    static final String[] PALETTE_DESCRIPTIONS={"Lesní zelená, krémová a hnědá","Bordó, smetanová a medová","Tmavě modrá, šedá a petrolejová"};
    int CREAM,GREEN,BROWN,INK,SOFT,MUTED;
    static final int WHITE=0xffffffff;
    int paletteIndex=0, fontSize=0, sortMode=0;
    static final String[] FONT_LABELS={"Normální","Větší","Extra velké"};
    static final String[] SORT_LABELS={"Nejnovější","Název A–Z","Nejlépe hodnocené","Naposledy vařené"};
    int voiceTarget=0;
    static final int MIC_PERMISSION=107;
    SpeechRecognizer speech;
    AlertDialog voiceDialog;
    boolean aboutOpen=false;
    JSONArray shopping=new JSONArray();
    String scaledId=""; int scaledPortions=0;
    int sp(int base){return base+(fontSize==1?3:fontSize==2?6:0);}
    void applyPalette(int index){
        paletteIndex=(index>=0&&index<PALETTES.length)?index:0;
        int[] p=PALETTES[paletteIndex];CREAM=p[0];GREEN=p[1];BROWN=p[2];INK=p[3];SOFT=p[4];MUTED=p[5];
        int style=paletteIndex==1?R.style.AppThemeWine:paletteIndex==2?R.style.AppThemeBlue:R.style.AppTheme;
        getTheme().applyStyle(style,true);
        getWindow().setStatusBarColor(CREAM);getWindow().setNavigationBarColor(GREEN);
    }
    static final int PHOTO=101, CAMERA=102, BACKUP=103, RESTORE=104, PDF=105, VOICE=106, SAVE_ORIGINAL=108;
    static final String REPO="https://github.com/carbik007/Carbolova-kucharka", API="https://api.github.com/repos/carbik007/Carbolova-kucharka/releases/latest";
    final String[] categories={"Polévky","Hlavní jídla","Moučníky","Saláty","Zavařování","Pečivo","Ostatní"};
    JSONArray recipes=new JSONArray();
    LinearLayout root, body, list;
    EditText title,portions,minutes,ingredients,steps,notes,source;
    Spinner categorySpinner; String selectedCategory="Ostatní";
    static final String NEW_CATEGORY="＋ Přidat vlastní kategorii…";
    ImageView originalView, foodView;
    String original="",food="",editingId="",query="",filter="";
    boolean favoriteOnly=false, captureOriginal=true, editMode=false, updateChecking=false;
    File cameraFile; ArrayList<JSONObject> pdfItems;
    boolean simpleBrowse=false,recipeListScreen=false,timerPage=false;
    LinearLayout timerCards;
    Runnable timerReturn;
    final Handler timerHandler=new Handler(Looper.getMainLooper());
    final HashMap<String,TextView> timerClocks=new HashMap<>();
    final HashMap<String,String> timerStates=new HashMap<>();
    final HashMap<String,String> observedTimerStates=new HashMap<>();
    final HashMap<String,HashSet<Integer>> cookChecks=new HashMap<>();
    boolean timerForeground=false;
    android.speech.tts.TextToSpeech tts;
    boolean ttsReady=false;
    Runnable waitingTts;
    final Runnable timerTick=new Runnable(){public void run(){if(!timerForeground)return;tickTimers();timerHandler.postDelayed(this,500);}};

    private static final long INTRO_MS=2400;
    private final Handler introHandler=new Handler(Looper.getMainLooper());
    private boolean introShowing;
    private File draftStateFile;
    private android.animation.AnimatorSet introAnimation;
    private final Runnable finishIntroTask=this::finishIntro;
    @Override public void onCreate(Bundle b){
        super.onCreate(b);
        applyPalette(getPreferences(0).getInt("palette",0));
        fontSize=Math.max(0,Math.min(2,getPreferences(0).getInt("fontSize",0)));
        sortMode=Math.max(0,Math.min(3,getPreferences(0).getInt("sortMode",0)));
        loadShopping();load();KitchenTimers.channel(this);
        if(b!=null && (b.containsKey("draft")||b.containsKey("draftFile"))){
            try{JSONObject restored;if(b.containsKey("draftFile")){String filename=b.getString("draftFile","");if(!filename.matches("draft-[a-zA-Z0-9-]+[.]json"))throw new IOException();draftStateFile=new File(getCacheDir(),filename);try(InputStream in=new FileInputStream(draftStateFile)){restored=new JSONObject(read(in,32*1024*1024));}}else restored=new JSONObject(b.getString("draft"));edit(restored);captureOriginal=b.getBoolean("captureOriginal",true);voiceTarget=b.getInt("voiceTarget",0);String p=b.getString("cameraFile");if(p!=null)cameraFile=new File(p);}
            catch(Exception e){home();toast("Rozpracovaný recept se nepodařilo obnovit.");}
            checkUpdate(false);
        }else if(getIntent().getBooleanExtra("openTimers",false)){
            getIntent().removeExtra("openTimers");timersScreen(null);
        }else if(b==null&&android.animation.ValueAnimator.areAnimatorsEnabled()){
            showIntro();
        }else{
            home();showWelcomeAndCheck();
        }
    }
    void showIntro(){
        introShowing=true;
        FrameLayout splash=new FrameLayout(this);splash.setBackgroundColor(CREAM);setContentView(splash);
        LinearLayout composition=column();composition.setGravity(Gravity.CENTER);composition.setPadding(dp(18),dp(12),dp(18),dp(12));
        FrameLayout.LayoutParams center=new FrameLayout.LayoutParams(-1,-2,Gravity.CENTER);splash.addView(composition,center);
        int size=Math.min(dp(188),Math.round(getResources().getDisplayMetrics().widthPixels*.53f));
        FrameLayout portrait=new FrameLayout(this);composition.addView(portrait,new LinearLayout.LayoutParams(size,size));
        View halo=new View(this);GradientDrawable circle=new GradientDrawable();circle.setShape(GradientDrawable.OVAL);circle.setColor(SOFT);halo.setBackground(circle);
        FrameLayout.LayoutParams haloParams=new FrameLayout.LayoutParams(size*9/10,size*9/10,Gravity.CENTER);portrait.addView(halo,haloParams);
        WinkingMascot face=new WinkingMascot(this);
        portrait.addView(face,new FrameLayout.LayoutParams(-1,-1,Gravity.CENTER));
        gap(composition,19);
        TextView heading=text("Carbolova kuchařka",27,GREEN,true);heading.setGravity(Gravity.CENTER);heading.setTypeface(Typeface.create("serif",Typeface.BOLD));add(composition,heading);
        gap(composition,7);
        TextView sub=text("Naše rodinné recepty",16,MUTED,false);sub.setGravity(Gravity.CENTER);add(composition,sub);
        gap(composition,14);
        View rule=new View(this);rule.setBackground(bg(BROWN,2));composition.addView(rule,new LinearLayout.LayoutParams(dp(42),dp(3)));
        TextView skip=text("Přeskočit ›",14,MUTED,true);skip.setGravity(Gravity.CENTER);skip.setPadding(dp(15),dp(12),dp(15),dp(12));
        FrameLayout.LayoutParams skipParams=new FrameLayout.LayoutParams(-2,-2,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);skipParams.bottomMargin=dp(12);splash.addView(skip,skipParams);skip.setOnClickListener(v->finishIntro());
        // One small nod, a soft scale-in and a quiet title reveal. No audio or external media.
        portrait.setAlpha(0f);portrait.setScaleX(.78f);portrait.setScaleY(.78f);heading.setAlpha(0f);sub.setAlpha(0f);rule.setAlpha(0f);
        android.animation.ObjectAnimator appear=android.animation.ObjectAnimator.ofFloat(portrait,"alpha",0f,1f);appear.setDuration(400);
        android.animation.ObjectAnimator sx=android.animation.ObjectAnimator.ofFloat(portrait,"scaleX",.78f,1.04f,1f);sx.setDuration(700);
        android.animation.ObjectAnimator sy=android.animation.ObjectAnimator.ofFloat(portrait,"scaleY",.78f,1.04f,1f);sy.setDuration(700);
        android.animation.ObjectAnimator nod=android.animation.ObjectAnimator.ofFloat(face,"rotation",0f,-7f,5f,0f);nod.setStartDelay(500);nod.setDuration(850);
        android.animation.ObjectAnimator label=android.animation.ObjectAnimator.ofFloat(heading,"alpha",0f,1f);label.setStartDelay(450);label.setDuration(550);
        android.animation.ObjectAnimator line=android.animation.ObjectAnimator.ofFloat(rule,"alpha",0f,1f);line.setStartDelay(700);line.setDuration(400);
        android.animation.ObjectAnimator desc=android.animation.ObjectAnimator.ofFloat(sub,"alpha",0f,1f);desc.setStartDelay(700);desc.setDuration(500);
        android.animation.ValueAnimator wink=android.animation.ValueAnimator.ofFloat(0f,1f,1f,0f);wink.setStartDelay(1370);wink.setDuration(430);wink.addUpdateListener(a->face.setWink((float)a.getAnimatedValue()));
        introAnimation=new android.animation.AnimatorSet();introAnimation.playTogether(appear,sx,sy,nod,label,line,desc,wink);introAnimation.start();
        introHandler.postDelayed(finishIntroTask,INTRO_MS);
    }
    void finishIntro(){
        if(!introShowing||isFinishing()||isDestroyed())return;introShowing=false;
        introHandler.removeCallbacks(finishIntroTask);if(introAnimation!=null){introAnimation.cancel();introAnimation=null;}
        home();showWelcomeAndCheck();
    }
    void showWelcomeAndCheck(){
        if(!getPreferences(0).getBoolean("welcome",false)){
            AlertDialog welcome=new AlertDialog.Builder(this).setTitle("Pro našeho dědečka").setIcon(R.drawable.mascot).setMessage("Aby se všechny dobré recepty, kuchařské nápady a tajemství naší rodiny uchovaly i pro další generace.\n\nS láskou, Vánoce 2026").setPositiveButton("Otevřít kuchařku",(d,w)->getPreferences(0).edit().putBoolean("welcome",true).apply()).create();
            welcome.setOnDismissListener(d->checkUpdate(false));welcome.show();
        }else checkUpdate(false);
    }
    @Override protected void onSaveInstanceState(Bundle b){
        super.onSaveInstanceState(b);if(!editMode)return;
        // A photo can exceed Android's Binder state limit. Keep the draft in private local cache,
        // and only the reference in the instance Bundle when the user opens a different app.
        try{
            if(draftStateFile==null)draftStateFile=new File(getCacheDir(),"draft-"+UUID.randomUUID()+".json");
            android.util.AtomicFile af=new android.util.AtomicFile(draftStateFile);FileOutputStream stream=null;
            try{stream=af.startWrite();stream.write(draft().toString().getBytes(StandardCharsets.UTF_8));af.finishWrite(stream);}
            catch(Exception e){if(stream!=null)af.failWrite(stream);throw e;}
            b.putString("draftFile",draftStateFile.getName());
        }catch(Exception e){toast("Dočasnou zálohu receptu se nepodařilo vytvořit. Před opuštěním jej uložte.");}
        b.putBoolean("captureOriginal",captureOriginal);b.putInt("voiceTarget",voiceTarget);if(cameraFile!=null)b.putString("cameraFile",cameraFile.getAbsolutePath());
    }
    void clearDraftState(){if(draftStateFile!=null){new android.util.AtomicFile(draftStateFile).delete();draftStateFile=null;}}

    int dp(int d){return Math.round(d*getResources().getDisplayMetrics().density);}
    GradientDrawable bg(int color,int radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;}
    LinearLayout column(){LinearLayout a=new LinearLayout(this);a.setOrientation(1);return a;}
    LinearLayout row(){LinearLayout a=new LinearLayout(this);a.setOrientation(0);a.setGravity(Gravity.CENTER_VERTICAL);return a;}
    TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(sp(size));t.setTextColor(color);if(bold)t.setTypeface(null,Typeface.BOLD);return t;}
    void gap(LinearLayout l,int n){View v=new View(this);l.addView(v,new LinearLayout.LayoutParams(1,dp(n)));}
    void add(LinearLayout l,View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);l.addView(v,p);}
    void button(LinearLayout l,String s,int color,Runnable f){TextView v=text(s,17,WHITE,true);v.setGravity(Gravity.CENTER);v.setPadding(dp(12),dp(15),dp(12),dp(15));v.setBackground(bg(color,9));v.setOnClickListener(x->f.run());add(l,v);gap(l,8);}
    void small(LinearLayout l,String s,Runnable f){TextView v=text(s,15,GREEN,true);v.setGravity(Gravity.CENTER);v.setPadding(dp(8),dp(12),dp(8),dp(12));v.setBackground(bg(SOFT,8));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(2),dp(2),dp(2),dp(2));l.addView(v,p);v.setOnClickListener(x->f.run());}
    void screen(String label, boolean back){
        recipeListScreen=false;timerPage=false;stopReading();getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        root=column(); root.setBackgroundColor(CREAM);setContentView(root);
        LinearLayout header=row();header.setPadding(dp(14),dp(9),dp(14),dp(9));header.setBackgroundColor(GREEN);
        if(back){TextView b=text("‹",32,WHITE,true);b.setPadding(dp(4),0,dp(14),0);b.setContentDescription("Zpět");b.setOnClickListener(v->onBackPressed());header.addView(b);}
        ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.mascot);logo.setScaleType(ImageView.ScaleType.FIT_CENTER);header.addView(logo,new LinearLayout.LayoutParams(dp(54),dp(54)));
        TextView h=text(label,22,WHITE,true);h.setPadding(dp(10),0,0,0);header.addView(h,new LinearLayout.LayoutParams(0,-2,1));add(root,header);
        ScrollView sv=new ScrollView(this);sv.setFillViewport(true);body=column();body.setPadding(dp(16),dp(16),dp(16),dp(24));sv.addView(body);root.addView(sv,new LinearLayout.LayoutParams(-1,0,1));
    }
    boolean keepRecipeScreenOn(){return getPreferences(0).getBoolean("keepRecipeScreenOn",false);}
    void applyRecipeScreenPreference(){if(keepRecipeScreenOn())getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);}
    boolean simpleMode(){return getPreferences(0).getBoolean("simpleMode",false);}
    void home(){if(simpleMode()&&!simpleBrowse){simpleHome();return;}fullHome();}
    void simpleHome(){
        editMode=false;screen("Carbolova kuchařka",false);getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        add(body,text("Moje rodinné recepty",24,INK,true));gap(body,8);add(body,text(recipes.length()+" uložených receptů",16,MUTED,false));gap(body,14);
        largeHomeButton("Moje recepty",GREEN,()->{simpleBrowse=true;query="";filter="";favoriteOnly=false;fullHome();});
        largeHomeButton("＋ Přidat recept",BROWN,()->edit(new JSONObject()));
        largeHomeButton("Co mám doma?",GREEN,this::pantryScreen);
        largeHomeButton("Minutky",BROWN,()->timersScreen(null));
        largeHomeButton("Nákupní seznam",GREEN,this::shoppingScreen);
        largeHomeButton("Nastavení",MUTED,this::settings);
    }
    void largeHomeButton(String label,int color,Runnable f){TextView v=text(label,23,WHITE,true);v.setGravity(Gravity.CENTER);v.setMinHeight(dp(78));v.setPadding(dp(12),dp(15),dp(12),dp(15));v.setBackground(bg(color,10));v.setOnClickListener(w->f.run());add(body,v);gap(body,10);}
    void fullHome(){
        editMode=false;getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);screen("Carbolova kuchařka",false);recipeListScreen=true;
        if(simpleMode())button(body,"Zpět na jednoduchou obrazovku",MUTED,()->{simpleBrowse=false;home();});
        TextView intro=text("Moje rodinné recepty",24,INK,true);add(body,intro);gap(body,6);
        add(body,text(recipes.length()+" uložených receptů",15,MUTED,false));gap(body,16);
        button(body,"＋ Přidat recept",GREEN,()->edit(new JSONObject()));
        button(body,"Vyfotit nebo načíst recept",BROWN,()->{edit(new JSONObject());chooseImage(true);});
        button(body,"Importovat recept z internetu",GREEN,this::importWeb);
        EditText search=new EditText(this);search.setSingleLine(true);search.setTextSize(sp(17));search.setTextColor(INK);search.setHintTextColor(MUTED);search.setHint("Hledat název nebo surovinu");search.setPadding(dp(12),dp(10),dp(12),dp(10));search.setBackground(bg(WHITE,9));search.setText(query);add(body,search);gap(body,10);
        LinearLayout controls=row();small(controls,filter.isEmpty()?"Všechny kategorie":filter,()->categoryFilter());small(controls,favoriteOnly?"♥ Oblíbené":"♡ Oblíbené",()->{favoriteOnly=!favoriteOnly;home();});add(body,controls);
        LinearLayout more=row();small(more,"Co dnes uvařit?",this::randomRecipe);small(more,"Nastavení",this::settings);add(body,more);
        LinearLayout tools=row();small(tools,"Nákupní seznam",this::shoppingScreen);small(tools,"Převod jednotek",this::unitScreen);add(body,tools);
        LinearLayout cookingTools=row();small(cookingTools,"Minutky",()->timersScreen(null));small(cookingTools,"Co mám doma?",this::pantryScreen);add(body,cookingTools);
        LinearLayout sort=row();small(sort,"Řazení: "+SORT_LABELS[sortMode],()->new AlertDialog.Builder(this).setTitle("Řadit recepty").setSingleChoiceItems(SORT_LABELS,sortMode,(d,pos)->{sortMode=pos;getPreferences(0).edit().putInt("sortMode",pos).apply();d.dismiss();home();}).setNegativeButton("Zrušit",null).show());add(body,sort);gap(body,14);
        list=column();add(body,list);
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){query=s.toString();renderList();}public void afterTextChanged(Editable e){}});
        renderList();
    }
    String normalized(String s){return Normalizer.normalize(s,Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT);}
    ArrayList<JSONObject> matching(){ArrayList<JSONObject> r=new ArrayList<>();String q=normalized(query);for(int i=0;i<recipes.length();i++){JSONObject x=recipes.optJSONObject(i);if(x==null)continue;if(favoriteOnly&&!x.optBoolean("fav"))continue;if(!filter.isEmpty()&&!filter.equals(x.optString("category")))continue;if(!normalized(x.optString("title")+" "+x.optString("ingredients")).contains(q))continue;r.add(x);}
        if(sortMode==1)r.sort((a,b)->java.text.Collator.getInstance(new Locale("cs","CZ")).compare(a.optString("title"),b.optString("title")));
        else if(sortMode==2)r.sort((a,b)->Integer.compare(b.optInt("rating"),a.optInt("rating")));
        else if(sortMode==3)r.sort((a,b)->Long.compare(b.optLong("lastCooked"),a.optLong("lastCooked")));
        else {Collections.reverse(r);r.sort((a,b)->Long.compare(b.optLong("createdAt"),a.optLong("createdAt")));}
        return r;}
    void renderList(){list.removeAllViews();ArrayList<JSONObject> found=matching();if(found.isEmpty())add(list,text("Žádné recepty k zobrazení. Přidejte recept nebo změňte filtr.",17,INK,false));
        for(JSONObject x:found){LinearLayout card=row();card.setPadding(dp(12),dp(14),dp(12),dp(14));card.setBackground(bg(WHITE,12));String photo=x.optString("food");ImageView iv=new ImageView(this);iv.setScaleType(ImageView.ScaleType.CENTER_CROP);Bitmap bmp=bitmap(photo);if(bmp!=null)iv.setImageBitmap(bmp);else{iv.setImageResource(R.drawable.mascot);iv.setScaleType(ImageView.ScaleType.FIT_CENTER);}card.addView(iv,new LinearLayout.LayoutParams(dp(66),dp(66)));LinearLayout labels=column();labels.setPadding(dp(12),0,0,0);add(labels,text(x.optString("title")+(x.optBoolean("fav")?"  ♥":""),20,INK,true));add(labels,text(x.optString("category","Ostatní")+" · "+x.optString("minutes","—")+" min"+(x.optInt("rating")>0?" · "+x.optInt("rating")+" ★":""),15,MUTED,false));card.addView(labels,new LinearLayout.LayoutParams(0,-2,1));card.setOnClickListener(v->detail(x));add(list,card);gap(list,9);}
    }
    LinkedHashSet<String> availableCategories(){
        LinkedHashSet<String> cats=new LinkedHashSet<>(Arrays.asList(categories));
        TreeSet<String> custom=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        custom.addAll(getPreferences(0).getStringSet("custom_categories",Collections.emptySet()));
        for(int i=0;i<recipes.length();i++){JSONObject x=recipes.optJSONObject(i);if(x!=null){String c=x.optString("category").trim();if(!c.isEmpty())custom.add(c);}}
        cats.addAll(custom);return cats;
    }
    void categoryFilter(){LinkedHashSet<String> cats=new LinkedHashSet<>();cats.add("Všechny kategorie");cats.addAll(availableCategories());String[] all=cats.toArray(new String[0]);new AlertDialog.Builder(this).setTitle("Kategorie").setItems(all,(d,k)->{filter=k==0?"":all[k];home();}).show();}
    void randomRecipe(){ArrayList<JSONObject> a=matching();if(a.isEmpty())toast("Nejdříve přidejte recept.");else detail(a.get(new Random().nextInt(a.size())));}
    void load(){try(FileInputStream in=openFileInput("recipes.json")){recipes=new JSONArray(read(in,80*1024*1024));}catch(FileNotFoundException e){}catch(Exception e){toast("Recepty se nepodařilo načíst. Původní soubor zůstává zachován.");}}
    boolean save(JSONArray data){File target=new File(getFilesDir(),"recipes.json");android.util.AtomicFile af=new android.util.AtomicFile(target);FileOutputStream out=null;try{out=af.startWrite();out.write(data.toString().getBytes(StandardCharsets.UTF_8));af.finishWrite(out);recipes=data;return true;}catch(Exception e){if(out!=null)af.failWrite(out);toast("Uložení se nezdařilo.");return false;}}
    void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    EditText field(String label,String value,boolean multi){add(body,text(label,16,GREEN,true));EditText e=new EditText(this);e.setTextSize(sp(18));e.setTextColor(INK);e.setText(value);e.setBackground(bg(WHITE,8));e.setPadding(dp(12),dp(12),dp(12),dp(12));e.setInputType(multi?android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES:android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);e.setMinLines(multi?4:1);e.setGravity(Gravity.TOP|Gravity.START);add(body,e);gap(body,12);return e;}
    ImageView preview(String s){ImageView v=new ImageView(this);v.setScaleType(ImageView.ScaleType.FIT_CENTER);Bitmap b=bitmap(s);v.setImageBitmap(b);if(b==null)v.setVisibility(View.GONE);add(body,v);v.getLayoutParams().height=dp(200);return v;}
    void showOriginalPhoto(String encoded){
        Bitmap b=bitmap(encoded);if(b==null){toast("Nejdříve přidejte fotografii receptu.");return;}
        Dialog dialog=new Dialog(this,android.R.style.Theme_Material_Light_NoActionBar);
        LinearLayout page=column();page.setBackgroundColor(CREAM);
        LinearLayout header=row();header.setBackgroundColor(GREEN);header.setPadding(dp(8),dp(8),dp(8),dp(8));
        TextView heading=text("Originál receptu",21,WHITE,true);heading.setPadding(dp(8),0,0,0);header.addView(heading,new LinearLayout.LayoutParams(0,-2,1));
        Button close=new Button(this);close.setText("Zavřít");close.setOnClickListener(v->dialog.dismiss());header.addView(close);add(page,header);
        ZoomPhotoView photo=new ZoomPhotoView(this,b);page.addView(photo,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout controls=row();controls.setPadding(dp(8),dp(4),dp(8),dp(4));
        photoButton(controls,"−","Zmenšit",()->photo.zoomBy(1/1.5f));photoButton(controls,"Celá fotka","Zobrazit celou fotografii",photo::reset);photoButton(controls,"+","Zvětšit",()->photo.zoomBy(1.5f));add(page,controls);
        TextView hint=text("Zvětšení dvěma prsty nebo dvojitým klepnutím. Tažením posunete fotografii.",14,MUTED,false);hint.setGravity(Gravity.CENTER);hint.setPadding(dp(10),0,dp(10),dp(10));add(page,hint);
        dialog.setContentView(page);dialog.show();Window window=dialog.getWindow();if(window!=null){window.setLayout(-1,-1);window.setStatusBarColor(GREEN);window.setNavigationBarColor(GREEN);if(keepRecipeScreenOn())window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);}
    }
    void photoButton(LinearLayout row,String label,String description,Runnable click){
        Button b=new Button(this);b.setText(label);b.setTextSize(sp(18));b.setContentDescription(description);b.setAllCaps(false);b.setOnClickListener(v->click.run());row.addView(b,new LinearLayout.LayoutParams(0,-2,1));
    }
    void externalOcrDialog(){
        if(original.isEmpty()){toast("Nejdříve vyfoťte nebo načtěte recept.");return;}
        LinearLayout p=dialogPanel();
        add(p,text("1. Sdílejte fotografii do ChatGPT, pokud je v nabídce, nebo ji uložte do složky Obrázky/Stažené a otevřete v Google Fotkách pomocí Lens.\n2. Nechte nástroj přepsat text a zkopírujte výsledek.\n3. Vraťte se do kuchařky a vložte přepis. Zkontrolujte hlavně čísla a jednotky.\n\nFotografie se nikam neodesílá automaticky; externí služba ji může zpracovat online.",17,INK,false));gap(p,12);
        AlertDialog d=panelDialog("Přepis receptu bez API",p);
        leaveAction(p,"SDÍLET FOTOGRAFII",GREEN,()->{d.dismiss();shareOriginalForOcr();});
        leaveAction(p,"ULOŽIT FOTOGRAFII DO TELEFONU",BROWN,()->{d.dismiss();createDoc(SAVE_ORIGINAL,"image/jpeg","Recept-original.jpg");});
        leaveAction(p,"ZKOPÍROVAT ZADÁNÍ PRO CHATGPT",GREEN,()->{
            android.content.ClipboardManager c=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
            c.setPrimaryClip(ClipData.newPlainText("Zadání pro přepis","Přepiš přesně český ručně psaný recept z fotografie. Uveď název na prvním řádku, pak nadpis Ingredience a každou surovinu s množstvím na novém řádku. Pokud je vidět postup, přidej nadpis Postup. Nejasná slova nebo čísla označ [nečitelné], nic si nedomýšlej. Nevymýšlej postup ani množství."));toast("Zadání zkopírováno.");
        });
        leaveAction(p,"VLOŽIT ZKOPÍROVANÝ PŘEPIS",GREEN,()->{d.dismiss();pasteRecipe();});
        leaveAction(p,"ZAVŘÍT",MUTED,d::dismiss);d.show();
    }
    void shareOriginalForOcr(){
        try{
            File dir=new File(getCacheDir(),"shared_recipes");dir.mkdirs();
            File f=File.createTempFile("recept-original-",".jpg",dir);
            try(FileOutputStream out=new FileOutputStream(f)){out.write(android.util.Base64.decode(original,android.util.Base64.DEFAULT));}
            Uri uri=FileProvider.getUriForFile(this,getPackageName()+".files",f);
            Intent share=new Intent(Intent.ACTION_SEND);share.setType("image/jpeg");share.putExtra(Intent.EXTRA_STREAM,uri);share.setClipData(ClipData.newRawUri("Fotografie receptu",uri));share.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(share,"Otevřít fotografii receptu v jiné aplikaci"));
        }catch(Exception e){toast("Sdílení se nezdařilo. Zkuste uložit fotografii do telefonu.");}
    }
    Bitmap bitmap(String s){if(s==null||s.isEmpty())return null;try{byte[] b=android.util.Base64.decode(s,android.util.Base64.DEFAULT);return BitmapFactory.decodeByteArray(b,0,b.length);}catch(Exception e){return null;}}
    JSONObject base;
    void edit(JSONObject x){
        editMode=true;base=x;editingId=x.optString("id");original=x.optString("original");food=x.optString("food");screen(editingId.isEmpty()?"Nový recept":"Upravit recept",true);
        title=field("Název receptu *",x.optString("title"),false);
        add(body,text("Kategorie",16,GREEN,true));
        selectedCategory=x.optString("category","Ostatní").trim();
        if(selectedCategory.isEmpty())selectedCategory="Ostatní";
        categorySpinner=new Spinner(this,Spinner.MODE_DROPDOWN);
        categorySpinner.setContentDescription("Kategorie receptu");
        categorySpinner.setPopupBackgroundDrawable(bg(WHITE,8));
        categorySpinner.setBackgroundTintList(android.content.res.ColorStateList.valueOf(GREEN));
        LinearLayout spinnerBox=column();spinnerBox.setBackground(bg(WHITE,8));
        spinnerBox.setPadding(dp(6),0,dp(6),0);add(spinnerBox,categorySpinner);add(body,spinnerBox);gap(body,12);
        populateCategorySpinner(selectedCategory);
        portions=field("Počet porcí",x.optString("portions"),false);portions.setInputType(2);
        minutes=field("Doba přípravy (minuty)",x.optString("minutes"),false);minutes.setInputType(2);
        ingredients=field("Ingredience – jedna surovina na řádek",x.optString("ingredients"),true);
        button(body,"🎙 Nadiktovat ingredience",BROWN,()->dictate(1));
        steps=field("Postup přípravy",x.optString("steps"),true);
        button(body,"🎙 Nadiktovat postup",BROWN,()->dictate(2));
        notes=field("Poznámky a tipy",x.optString("notes"),true);
        source=field("Autor / zdroj",x.optString("source"),false);
        button(body,"Vložit text receptu / rozdělit na pole",GREEN,this::pasteRecipe);
        button(body,"Fotografie originálního receptu / OCR",BROWN,()->chooseImage(true));originalView=preview(original);
        originalView.setContentDescription("Zvětšit fotografii originálu");originalView.setOnClickListener(v->showOriginalPhoto(original));
        LinearLayout photoActions=row();small(photoActions,"Zvětšit originál",()->showOriginalPhoto(original));small(photoActions,"Znovu rozpoznat text",()->{Bitmap b=bitmap(original);if(b!=null)ocrOptions(b);else toast("Nejdříve přidejte fotografii.");});add(body,photoActions);gap(body,6);
        button(body,"Přepis přes Google Lens / ChatGPT",BROWN,this::externalOcrDialog);
        button(body,"Vložit fotografii hotového jídla",BROWN,()->chooseImage(false));foodView=preview(food);
        button(body,"Uložit recept",GREEN,this::saveDraft);button(body,"Zrušit",MUTED,()->confirmLeave());
    }
    void populateCategorySpinner(String current){
        categorySpinner.setOnItemSelectedListener(null);
        LinkedHashSet<String> cats=availableCategories();
        if(current!=null&&!current.isEmpty())cats.add(current);
        ArrayList<String> values=new ArrayList<>(cats);values.add(NEW_CATEGORY);
        ArrayAdapter<String> adapter=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,values){
            @Override public View getView(int position,View convertView,android.view.ViewGroup parent){
                TextView v=(TextView)super.getView(position,convertView,parent);v.setTextColor(INK);v.setTextSize(sp(18));v.setPadding(dp(12),dp(14),dp(8),dp(14));return v;
            }
            @Override public View getDropDownView(int position,View convertView,android.view.ViewGroup parent){
                TextView v=(TextView)super.getDropDownView(position,convertView,parent);v.setTextColor(position==values.size()-1?GREEN:INK);v.setTextSize(sp(18));v.setMinHeight(dp(52));v.setPadding(dp(16),dp(12),dp(12),dp(12));return v;
            }
        };
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        categorySpinner.setAdapter(adapter);
        int selected=values.indexOf(current);categorySpinner.setSelection(selected>=0?selected:values.indexOf("Ostatní"),false);
        categorySpinner.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            @Override public void onNothingSelected(android.widget.AdapterView<?> p){}
            @Override public void onItemSelected(android.widget.AdapterView<?> p,View v,int pos,long id){
                String picked=values.get(pos);
                if(!NEW_CATEGORY.equals(picked)){selectedCategory=picked;return;}
                String previous=selectedCategory;
                EditText custom=new EditText(MainActivity.this);custom.setSingleLine(true);custom.setHint("Např. Omáčky");
                AlertDialog dialog=new AlertDialog.Builder(MainActivity.this).setTitle("Vlastní kategorie").setView(custom)
                    .setPositiveButton("Přidat",null).setNegativeButton("Zrušit",(d,w)->populateCategorySpinner(previous))
                    .setOnCancelListener(d->populateCategorySpinner(previous)).create();
                dialog.setOnShowListener(d->dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b->{
                    String name=custom.getText().toString().trim();
                    if(name.isEmpty()||name.equals(NEW_CATEGORY)){custom.setError("Zadejte název kategorie");return;}
                    for(String c:availableCategories())if(c.equalsIgnoreCase(name)){name=c;break;}
                    Set<String> saved=new HashSet<>(getPreferences(0).getStringSet("custom_categories",Collections.emptySet()));
                    if(!Arrays.asList(categories).contains(name))saved.add(name);
                    getPreferences(0).edit().putStringSet("custom_categories",saved).apply();
                    selectedCategory=name;dialog.dismiss();populateCategorySpinner(name);
                }));
                dialog.show();
            }
        });
    }
    void paletteSettings(){
        add(body,text("Barevné schéma",21,GREEN,true));gap(body,6);
        for(int index=0;index<PALETTES.length;index++){
            final int choice=index;int[] p=PALETTES[index];
            LinearLayout card=row();card.setPadding(dp(12),dp(12),dp(12),dp(12));card.setBackground(bg(index==paletteIndex?SOFT:WHITE,10));
            LinearLayout colors=row();
            for(int j=0;j<3;j++){View sw=new View(this);sw.setBackground(bg(p[j],5));LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(18),dp(32));lp.setMargins(0,0,dp(3),0);colors.addView(sw,lp);}card.addView(colors);
            LinearLayout desc=column();desc.setPadding(dp(10),0,0,0);add(desc,text(PALETTE_NAMES[index],17,INK,true));add(desc,text(PALETTE_DESCRIPTIONS[index],13,MUTED,false));card.addView(desc,new LinearLayout.LayoutParams(0,-2,1));
            TextView mark=text(index==paletteIndex?"✓":"○",22,GREEN,true);card.addView(mark);
            card.setContentDescription(PALETTE_NAMES[index]+(index==paletteIndex?", zvoleno":""));
            card.setOnClickListener(v->{getPreferences(0).edit().putInt("palette",choice).apply();applyPalette(choice);settings();});
            add(body,card);gap(body,8);
        }
        gap(body,10);
    }
    JSONObject draft(){JSONObject d=new JSONObject();try{d.put("id",editingId);d.put("title",title.getText().toString().trim());d.put("category",selectedCategory);d.put("portions",portions.getText().toString());d.put("minutes",minutes.getText().toString());d.put("ingredients",ingredients.getText().toString());d.put("steps",steps.getText().toString());d.put("notes",notes.getText().toString());d.put("source",source.getText().toString());d.put("original",original);d.put("food",food);d.put("fav",base.optBoolean("fav"));d.put("rating",base.optInt("rating"));d.put("createdAt",base.optLong("createdAt",System.currentTimeMillis()));d.put("lastCooked",base.optLong("lastCooked"));JSONArray history=base.optJSONArray("cookHistory");if(history!=null)d.put("cookHistory",history);}catch(Exception e){}return d;}
    void saveDraft(){saveDraft(false);}
    void saveDraft(boolean leaveAfterSave){JSONObject d=draft();if(d.optString("title").isEmpty()){title.setError("Zadejte název receptu");title.requestFocus();return;}try{if(editingId.isEmpty()){d.put("id",UUID.randomUUID().toString());d.put("createdAt",System.currentTimeMillis());}if(d.optString("category").isEmpty())d.put("category","Ostatní");JSONArray next=new JSONArray();boolean replaced=false;for(int i=0;i<recipes.length();i++){JSONObject r=recipes.optJSONObject(i);if(r!=null&&r.optString("id").equals(d.optString("id"))){next.put(d);replaced=true;}else next.put(r);}if(!replaced)next.put(d);if(save(next)){clearDraftState();toast("Recept uložen");if(leaveAfterSave)home();else detail(d);}}catch(Exception e){toast("Uložení se nezdařilo.");}}
    void chooseImage(boolean o){captureOriginal=o;new AlertDialog.Builder(this).setTitle(o?"Originál receptu":"Fotografie jídla").setItems(new String[]{"Vyfotit","Vybrat z galerie"},(d,i)->{if(i==1){Intent in=new Intent(Intent.ACTION_OPEN_DOCUMENT);in.setType("image/*");in.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(in,PHOTO);}else try{File dir=new File(getCacheDir(),"camera");dir.mkdirs();cameraFile=File.createTempFile("photo",".jpg",dir);Uri u=FileProvider.getUriForFile(this,getPackageName()+".files",cameraFile);Intent in=new Intent(MediaStore.ACTION_IMAGE_CAPTURE);in.putExtra(MediaStore.EXTRA_OUTPUT,u);in.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);in.setClipData(ClipData.newRawUri("Fotografie",u));startActivityForResult(in,CAMERA);}catch(Exception e){toast("Fotoaparát není dostupný.");}}).show();}
    void receiveImage(Uri uri){try{ImageDecoder.Source s=ImageDecoder.createSource(getContentResolver(),uri);Bitmap b=ImageDecoder.decodeBitmap(s,(decoder,info,src)->{int w=info.getSize().getWidth(),h=info.getSize().getHeight(),max=Math.max(w,h),limit=captureOriginal?3200:2400;if(max>limit)decoder.setTargetSize(Math.max(1,Math.round(w*(float)limit/max)),Math.max(1,Math.round(h*(float)limit/max)));decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);});ByteArrayOutputStream o=new ByteArrayOutputStream();b.compress(Bitmap.CompressFormat.JPEG,captureOriginal?93:90,o);String encoded=android.util.Base64.encodeToString(o.toByteArray(),android.util.Base64.NO_WRAP);if(captureOriginal){original=encoded;originalView.setImageBitmap(b);originalView.setVisibility(View.VISIBLE);ocrOptions(b);}else{food=encoded;foodView.setImageBitmap(b);foodView.setVisibility(View.VISIBLE);}}catch(Exception e){toast("Fotografii se nepodařilo načíst.");}}
    boolean ocrBusy=false;
    void ocrOptions(Bitmap photo){
        if(ocrBusy){toast("Rozpoznávání právě probíhá.");return;}
        LinearLayout p=dialogPanel();add(p,text("Rozpoznávání probíhá v telefonu. U rukopisu je výsledek orientační; vždy zkontrolujte hlavně množství a jednotky.",17,INK,false));gap(p,12);
        AlertDialog d=panelDialog("Rozpoznat recept?",p);
        leaveAction(p,"TIŠTĚNÝ TEXT",GREEN,()->{d.dismiss();recognizePhoto(photo,false);});
        leaveAction(p,"RUČNĚ PSANÝ TEXT (ZKUSIT)",BROWN,()->{d.dismiss();recognizePhoto(photo,true);});
        leaveAction(p,"PŘEPIS PŘES LENS / CHATGPT",GREEN,()->{d.dismiss();externalOcrDialog();});
        leaveAction(p,"JEN ULOŽIT FOTOGRAFII",MUTED,d::dismiss);d.show();
    }
    void recognizePhoto(Bitmap photo,boolean handwriting){
        if(ocrBusy)return;ocrBusy=true;
        EditText expectedTitle=title;String expectedOriginal=original;
        toast(handwriting?"Zvýrazňuji inkoust a zkouším rukopis…":"Rozpoznávám text…");
        if(handwriting)new Thread(()->{
            try{Bitmap enhanced=HandwritingPhoto.enhance(photo);runOnUiThread(()->{
                if(!isDestroyed()&&editMode&&title==expectedTitle&&original.equals(expectedOriginal))recognizeBitmap(enhanced,true,expectedTitle,expectedOriginal);
                else ocrBusy=false;
            });}catch(Exception e){runOnUiThread(()->{ocrBusy=false;toast("Zvýraznění se nezdařilo. Zkuste běžné rozpoznání.");});}
        }).start();
        else recognizeBitmap(photo,false,expectedTitle,expectedOriginal);
    }
    void recognizeBitmap(Bitmap photo,boolean handwriting,EditText expectedTitle,String expectedOriginal){
        com.google.mlkit.vision.text.TextRecognizer recognizer=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);
        recognizer.process(InputImage.fromBitmap(photo,0)).addOnSuccessListener(result->{
            recognizer.close();ocrBusy=false;
            if(isDestroyed()||!editMode||title!=expectedTitle||!original.equals(expectedOriginal))return;
            String raw=result.getText().trim();
            if(raw.isEmpty()){toast(handwriting?"Rukopis se nepodařilo přečíst. Zkuste běžné OCR, ostřejší fotku nebo diktování.":"Žádný čitelný text. Zkuste ostřejší fotografii.");return;}
            LinearLayout p=dialogPanel();
            add(p,text(handwriting?"Experimentální výsledek. Zkontrolujte každé slovo, čísla a jednotky podle originálu.":"Zkontrolujte text podle originálu.",16,MUTED,false));gap(p,8);
            EditText all=new EditText(this);all.setText(raw);all.setTextSize(sp(18));all.setMinLines(5);all.setGravity(Gravity.TOP|Gravity.START);add(p,all);gap(p,12);
            AlertDialog d=panelDialog("Rozpoznaný text – zkontrolujte",p);
            leaveAction(p,"ROZDĚLIT DO POLÍ",GREEN,()->{String[] parts=parse(all.getText().toString());if(title.getText().toString().trim().isEmpty())title.setText(parts[0]);append(ingredients,parts[1]);append(steps,parts[2]);d.dismiss();toast("Zkontrolujte ingredience a postup.");});
            leaveAction(p,"VLOŽIT CELÝ DO POSTUPU",BROWN,()->{append(steps,all.getText().toString());d.dismiss();});
            leaveAction(p,"ZRUŠIT",MUTED,d::dismiss);d.show();
        }).addOnFailureListener(e->{recognizer.close();ocrBusy=false;if(!isDestroyed()&&editMode&&title==expectedTitle)toast("Rozpoznání se nezdařilo. Originál zůstává uložen.");});
    }
    void append(EditText e,String s){if(!s.isEmpty())e.append((e.length()>0?"\n":"")+s);}
    static String[] parse(String raw){String[] lines=raw.split("\\r?\\n");String name="",ing="",step="";int mode=0;for(String line:lines){String l=line.trim();if(l.isEmpty())continue;String n=Normalizer.normalize(l,Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT);if(n.matches("^(ingredience|prisady|suroviny|potrebujeme|co budeme potrebovat)[: ]*$")){mode=1;continue;}if(n.matches("^(postup|priprava|postup pripravy|jak na to)[: ]*$")){mode=2;continue;}if(name.isEmpty()&&mode==0){name=l;continue;}if(mode==0){if(n.matches("^(\\d|[¼½¾]|[-•]).*")||n.matches(".*( g | kg | ml | lzice| lzicka| ks).*"))mode=1;else mode=2;}if(mode==1)ing+=(ing.isEmpty()?"":"\n")+l;else step+=(step.isEmpty()?"":"\n")+l;}return new String[]{name,ing,step};}
    void detail(JSONObject x){editMode=false;getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);if(!x.optString("id").equals(scaledId)){scaledId=x.optString("id");scaledPortions=0;}screen(x.optString("title"),true);applyRecipeScreenPreference();if(!x.optString("food").isEmpty())preview(x.optString("food"));add(body,text(x.optString("category")+"   ·   "+(scaledPortions>0?String.valueOf(scaledPortions):x.optString("portions","—"))+" porcí   ·   "+x.optString("minutes","—")+" min",16,GREEN,true));gap(body,12);
        LinearLayout rr=row();small(rr,x.optBoolean("fav")?"♥ Oblíbené":"♡ Oblíbit",()->{try{x.put("fav",!x.optBoolean("fav"));save(recipes);detail(x);}catch(Exception e){}});small(rr,"Upravit",()->edit(x));add(body,rr);gap(body,14);
        LinearLayout actions=row();small(actions,"Přepočítat porce",()->portionDialog(x));small(actions,"★ Hodnocení",()->ratingDialog(x));add(body,actions);gap(body,8);
        if(x.optInt("rating")>0)add(body,text("Hodnocení: "+ "★★★★★".substring(0,Math.min(5,Math.max(0,x.optInt("rating"))))+" ("+x.optInt("rating")+"/5)",17,GREEN,true));
        if(x.optLong("lastCooked")>0)add(body,text("Naposledy vařeno: "+dateLabel(x.optLong("lastCooked")),15,MUTED,false));gap(body,10);
        section("Ingredience",displayIngredients(x));if(scaledPortions>0)add(body,text("Množství na začátku řádku je přepočtené. Ostatní údaje zkontrolujte.",14,MUTED,false));
        button(body,"Přidat suroviny do nákupního seznamu",BROWN,()->addToShopping(x));
        section("Postup přípravy",x.optString("steps"));section("Poznámky",x.optString("notes"));section("Autor / zdroj",x.optString("source"));
        if(!x.optString("original").isEmpty())button(body,"Zobrazit originál receptu",BROWN,()->showOriginalPhoto(x.optString("original")));
        button(body,"Režim vaření",GREEN,()->cook(x));
        button(body,"Předčítat recept",GREEN,()->readingDialog(x));
        button(body,"Sdílet recept",BROWN,()->shareDialog(x));
        LinearLayout history=row();small(history,"Uvařeno dnes",()->markCooked(x));small(history,"Historie vaření",()->showHistory(x));add(body,history);gap(body,8);
        button(body,"Duplikovat recept",GREEN,()->duplicate(x));
        button(body,"Export do PDF",BROWN,()->{ArrayList<JSONObject> a=new ArrayList<>();a.add(displayRecipe(x));exportPdf(a);});
        button(body,"Odstranit recept",0xff9a4536,()->{LinearLayout p=dialogPanel();add(p,text(x.optString("title"),18,INK,true));gap(p,12);AlertDialog d=panelDialog("Odstranit recept?",p);leaveAction(p,"ODSTRANIT",0xffa52b2b,()->{JSONArray a=new JSONArray();for(int i=0;i<recipes.length();i++){JSONObject r=recipes.optJSONObject(i);if(r!=null&&!r.optString("id").equals(x.optString("id")))a.put(r);}if(save(a)){d.dismiss();home();}});leaveAction(p,"ZRUŠIT",MUTED,d::dismiss);d.show();});
    }
    void section(String heading,String value){if(value.isEmpty())return;add(body,text(heading,21,GREEN,true));gap(body,6);add(body,text(value,19,INK,false));gap(body,16);}
    void cook(JSONObject x){
        editMode=false;screen("Režim vaření",true);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        add(body,text(x.optString("title"),26,INK,true));gap(body,12);
        button(body,"Předčítat recept",GREEN,()->readingDialog(x));button(body,"Minutky",BROWN,()->timersScreen(()->cook(x)));
        add(body,text("Ingredience",22,GREEN,true));String key=x.optString("id")+":"+scaledPortions;HashSet<Integer> checked=cookChecks.computeIfAbsent(key,k->new HashSet<>());String[] ingredientLines=displayIngredients(x).split("\\n");for(int pos=0;pos<ingredientLines.length;pos++){String line=ingredientLines[pos];if(line.trim().isEmpty())continue;final int index=pos;CheckBox c=new CheckBox(this);c.setText(line);c.setTextSize(sp(21));c.setChecked(checked.contains(index));c.setOnCheckedChangeListener((b,on)->{if(on)checked.add(index);else checked.remove(index);});add(body,c);}gap(body,12);
        add(body,text("Postup",22,GREEN,true));add(body,text(x.optString("steps"),23,INK,false));gap(body,14);
        button(body,"Hotovo – zapsat do historie",GREEN,()->{getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);cookChecks.remove(key);markCooked(x);});button(body,"Ukončit bez zápisu",MUTED,()->{getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);cookChecks.remove(key);detail(x);});
    }
    LinearLayout dialogPanel(){LinearLayout p=column();p.setPadding(dp(18),dp(8),dp(18),dp(12));return p;}
    AlertDialog panelDialog(String label,LinearLayout content){ScrollView sc=new ScrollView(this);sc.addView(content);return new AlertDialog.Builder(this).setTitle(label).setView(sc).create();}
    void infoDialog(String label,String message,String primary,Runnable action,String secondary,Runnable other){
        LinearLayout p=dialogPanel();add(p,text(message,18,INK,false));gap(p,14);
        AlertDialog d=panelDialog(label,p);leaveAction(p,primary,GREEN,()->{d.dismiss();action.run();});if(secondary!=null)leaveAction(p,secondary,MUTED,()->{d.dismiss();if(other!=null)other.run();});d.show();
    }
    void shareDialog(JSONObject x){
        LinearLayout p=dialogPanel();add(p,text("Vyberte formát receptu. Aplikaci a příjemce zvolíte v nabídce Androidu.",18,INK,false));gap(p,12);
        AlertDialog d=panelDialog("Sdílet recept",p);
        leaveAction(p,"SDÍLET JAKO TEXT",GREEN,()->{d.dismiss();shareText(x);});leaveAction(p,"SDÍLET JAKO PDF",BROWN,()->{d.dismiss();sharePdf(x);});leaveAction(p,"ZRUŠIT",MUTED,d::dismiss);d.show();
    }
    String recipeText(JSONObject x){
        JSONObject r=displayRecipe(x);StringBuilder b=new StringBuilder("Carbolova kuchařka\n\n"+r.optString("title"));
        if(!r.optString("portions").isEmpty())b.append("\nPorcí: ").append(r.optString("portions"));if(!r.optString("minutes").isEmpty())b.append("\nDoba přípravy: ").append(r.optString("minutes")).append(" min");
        b.append("\n\nIngredience\n").append(r.optString("ingredients")).append("\n\nPostup\n").append(r.optString("steps"));
        if(!r.optString("notes").isEmpty())b.append("\n\nPoznámky\n").append(r.optString("notes"));if(!r.optString("source").isEmpty())b.append("\n\nZdroj: ").append(r.optString("source"));return b.toString();
    }
    void shareText(JSONObject x){
        Intent i=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT,x.optString("title")).putExtra(Intent.EXTRA_TEXT,recipeText(x));
        try{startActivity(Intent.createChooser(i,"Sdílet recept"));}catch(Exception e){toast("Sdílení textu není dostupné.");}
    }
    void sharePdf(JSONObject x){
        try{
            File dir=new File(getCacheDir(),"shared_recipes/"+UUID.randomUUID());if(!dir.mkdirs())throw new IOException();
            String safe=x.optString("title","Recept").replaceAll("[^\\p{L}\\p{N} _-]","_").trim();if(safe.isEmpty())safe="Recept";if(safe.length()>80)safe=safe.substring(0,80);
            File file=new File(dir,safe+".pdf");ArrayList<JSONObject> items=new ArrayList<>();items.add(displayRecipe(x));
            try(OutputStream out=new FileOutputStream(file)){writePdf(out,items);}
            Uri uri=FileProvider.getUriForFile(this,getPackageName()+".files",file);
            Intent i=new Intent(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM,uri).putExtra(Intent.EXTRA_SUBJECT,x.optString("title"));i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);i.setClipData(ClipData.newRawUri("Recept",uri));startActivity(Intent.createChooser(i,"Sdílet recept jako PDF"));
        }catch(Exception e){toast("PDF se nepodařilo sdílet.");}
    }
    void readingDialog(JSONObject x){
        LinearLayout p=dialogPanel();add(p,text("Vyberte, co má kuchařka přečíst nahlas.",18,INK,false));gap(p,12);AlertDialog d=panelDialog("Předčítání receptu",p);
        leaveAction(p,"CELÝ RECEPT",GREEN,()->{d.dismiss();readAloud(recipeText(x));});
        leaveAction(p,"INGREDIENCE",GREEN,()->{d.dismiss();readAloud(displayIngredients(x));});
        leaveAction(p,"POSTUP",GREEN,()->{d.dismiss();readAloud(x.optString("steps"));});
        leaveAction(p,"ZASTAVIT PŘEDČÍTÁNÍ",BROWN,()->{d.dismiss();stopReading();toast("Předčítání ukončeno.");});leaveAction(p,"ZAVŘÍT",MUTED,d::dismiss);d.show();
    }
    void stopReading(){waitingTts=null;if(tts!=null)tts.stop();}
    void readAloud(String value){
        if(value.trim().isEmpty()){toast("Není co předčítat.");return;}
        stopReading();
        Runnable speak=()->{if(!ttsReady||tts==null)return;int lang=tts.setLanguage(new Locale("cs","CZ"));if(lang<0){toast("Český hlas není dostupný. Zkontrolujte převod textu na řeč v nastavení telefonu.");return;}
            int max=Math.min(3000,android.speech.tts.TextToSpeech.getMaxSpeechInputLength());
            String[] lines=value.split("\\n+");int queue=android.speech.tts.TextToSpeech.QUEUE_FLUSH;
            for(String line:lines){String part=line.trim();while(!part.isEmpty()){int end=Math.min(max,part.length());if(end<part.length()){int cut=part.lastIndexOf(' ',end);if(cut>0)end=cut;}String chunk=part.substring(0,end);tts.speak(chunk,queue,null,UUID.randomUUID().toString());queue=android.speech.tts.TextToSpeech.QUEUE_ADD;part=part.substring(end).trim();}}toast("Předčítání spuštěno.");
        };
        if(ttsReady){speak.run();return;}
        waitingTts=speak;
        if(tts==null){tts=new android.speech.tts.TextToSpeech(this,status->runOnUiThread(()->{if(isDestroyed())return;ttsReady=status==android.speech.tts.TextToSpeech.SUCCESS;Runnable pending=waitingTts;waitingTts=null;if(ttsReady&&pending!=null)pending.run();else if(!ttsReady){if(tts!=null)tts.shutdown();tts=null;toast("Hlasovou službu se nepodařilo spustit.");}}));}
    }
    void importWeb(){
        EditText url=new EditText(this);url.setHint("https://…");url.setSingleLine(true);url.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_URI);
        AlertDialog ask=new AlertDialog.Builder(this).setTitle("Import z internetu").setMessage("Vložte odkaz na stránku s receptem. Aplikace načte veřejně dostupná data, která před uložením zkontrolujete.").setView(url).setPositiveButton("Načíst",null).setNegativeButton("Zrušit",null).create();
        ask.setOnShowListener(d->ask.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            String address=url.getText().toString().trim();if(!address.startsWith("https://")){url.setError("Zadejte úplný HTTPS odkaz");return;}
            ask.dismiss();ProgressDialog progress=ProgressDialog.show(this,"Načítám recept","Vyhledávám ingredience a postup…",true,false);
            new Thread(()->{try{JSONObject imported=WebRecipe.fetch(address);runOnUiThread(()->{progress.dismiss();if(isFinishing()||isDestroyed())return;edit(imported);toast("Zkontrolujte načtený recept a uložte jej.");});}catch(Exception e){runOnUiThread(()->{progress.dismiss();if(isFinishing()||isDestroyed())return;new AlertDialog.Builder(this).setTitle("Recept se nepodařilo načíst").setMessage("Web nemusí poskytovat strukturovaná data nebo může automatické načítání blokovat. Zkopírujte text receptu a použijte ruční import.").setPositiveButton("Vložit text",(dialog,w)->{JSONObject x=new JSONObject();try{x.put("source",address);}catch(Exception ignored){}edit(x);pasteRecipe();}).setNegativeButton("Zrušit",null).show();});}}).start();
        }));ask.show();
    }
    void pasteRecipe(){
        LinearLayout p=dialogPanel();EditText all=new EditText(this);all.setMinLines(6);all.setGravity(Gravity.TOP);all.setTextSize(sp(18));all.setHint("Vložte název, ingredience a postup…");add(p,all);gap(p,8);
        AlertDialog d=panelDialog("Vložit text receptu",p);
        leaveAction(p,"VLOŽIT ZE SCHRÁNKY",GREEN,()->{
            android.content.ClipboardManager c=(android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE);
            ClipData clip=c.getPrimaryClip();if(clip==null||clip.getItemCount()==0){toast("Schránka neobsahuje text.");return;}
            CharSequence copied=clip.getItemAt(0).getText();if(copied==null||copied.length()==0){toast("Schránka neobsahuje text.");return;}all.setText(copied);all.setSelection(all.length());
        });
        leaveAction(p,"ROZDĚLIT DO POLÍ",GREEN,()->{String[] r=parse(all.getText().toString());if(title.getText().toString().trim().isEmpty())title.setText(r[0]);append(ingredients,r[1]);append(steps,r[2]);d.dismiss();toast("Zkontrolujte rozdělení textu.");});
        leaveAction(p,"VLOŽIT CELÝ DO POSTUPU",BROWN,()->{append(steps,all.getText().toString());d.dismiss();});
        leaveAction(p,"ZRUŠIT",MUTED,d::dismiss);d.show();
    }
    void dictate(int target){
        voiceTarget=target;
        if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){
            requestPermissions(new String[]{android.Manifest.permission.RECORD_AUDIO},MIC_PERMISSION);return;
        }
        showVoiceDialog(true);
    }
    @Override public void onRequestPermissionsResult(int request,String[] permissions,int[] results){
        super.onRequestPermissionsResult(request,permissions,results);
        if(request==MIC_PERMISSION&&editMode)showVoiceDialog(results.length>0&&results[0]==PackageManager.PERMISSION_GRANTED);
        if(request==109&&timerPage)timersScreen(timerReturn);
    }
    Intent speechIntent(){
        Intent i=new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE,"cs-CZ");
        i.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true);
        // Let the device choose online/offline according to its available Czech model.
        i.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,3);
        return i;
    }
    void stopVoice(){
        SpeechRecognizer old=speech;speech=null;
        if(old!=null){try{old.cancel();}catch(Exception ignored){}try{old.destroy();}catch(Exception ignored){}}
    }
    // Visual state follows the recognizer callbacks, not merely the button press.
    static final int VOICE_IDLE=0, VOICE_CONNECTING=1, VOICE_LISTENING=2, VOICE_PROCESSING=3, VOICE_DONE=4, VOICE_ERROR=5;
    VoiceIndicator voiceIndicator;
    class VoiceIndicator {
        final TextView badge,status;
        final ProgressBar level;
        final Chronometer elapsed;
        final EditText transcript;
        final TextView start,offline,stop;
        final Handler handler=new Handler(Looper.getMainLooper());
        int state=VOICE_IDLE;
        final Runnable timeout=()->{if(voiceIndicator==this&&(state==VOICE_CONNECTING||state==VOICE_PROCESSING)){stopVoice();show(VOICE_ERROR,"Hlasová služba neodpověděla. Text je zachován, můžete zkusit znovu.");}};
        VoiceIndicator(LinearLayout parent,EditText input,boolean localAvailable){
            transcript=input;
            LinearLayout panel=column();panel.setPadding(dp(12),dp(10),dp(12),dp(10));panel.setBackground(bg(WHITE,9));
            badge=text("",20,WHITE,true);badge.setGravity(Gravity.CENTER);badge.setPadding(dp(8),dp(13),dp(8),dp(13));add(panel,badge);gap(panel,8);
            elapsed=new Chronometer(MainActivity.this);elapsed.setTextSize(sp(21));elapsed.setTextColor(INK);elapsed.setGravity(Gravity.CENTER);add(panel,elapsed);
            level=new ProgressBar(MainActivity.this,null,android.R.attr.progressBarStyleHorizontal);level.setMax(100);level.setProgressTintList(android.content.res.ColorStateList.valueOf(0xffc62828));level.setProgressBackgroundTintList(android.content.res.ColorStateList.valueOf(0xffe6e6e6));level.setContentDescription("Úroveň zvuku");panel.addView(level,new LinearLayout.LayoutParams(-1,dp(8)));
            gap(panel,8);status=text("",16,INK,false);status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);add(panel,status);add(parent,panel);gap(parent,8);
            add(parent,transcript);gap(parent,8);
            start=voiceAction(parent,"🎙 Začít / pokračovat v diktování",GREEN,()->startVoice(this,false));
            offline=localAvailable?voiceAction(parent,"Zkusit bez internetu",GREEN,()->startVoice(this,true)):null;
            stop=voiceAction(parent,"■ Zastavit nahrávání",0xffb71c1c,()->finishVoice(this));
            show(VOICE_IDLE,"Stiskněte tlačítko pro zahájení diktování.");
        }
        void show(int next,String message){
            handler.removeCallbacks(timeout);
            boolean entering=state!=VOICE_LISTENING&&next==VOICE_LISTENING;
            state=next;
            boolean listening=next==VOICE_LISTENING;
            boolean busy=listening||next==VOICE_CONNECTING||next==VOICE_PROCESSING;
            String name;int color;
            switch(next){
                case VOICE_CONNECTING:name="◷  PŘIPOJUJI MIKROFON";color=0xff805a14;break;
                case VOICE_LISTENING:name="●  NAHRÁVÁM";color=0xffb71c1c;break;
                case VOICE_PROCESSING:name="◷  ZPRACOVÁVÁM";color=0xff805a14;break;
                case VOICE_DONE:name="✓  NAHRÁVÁNÍ UKONČENO";color=0xff32633d;break;
                case VOICE_ERROR:name="!  NAHRÁVÁNÍ UKONČENO";color=0xff666666;break;
                default:name="■  MIKROFON VYPNUTÝ";color=0xff666666;
            }
            badge.setText(name);badge.setBackground(bg(color,8));status.setText(message);
            elapsed.setVisibility(listening?View.VISIBLE:View.GONE);level.setVisibility(listening?View.VISIBLE:View.GONE);
            if(entering){elapsed.setBase(SystemClock.elapsedRealtime());elapsed.start();level.setProgress(0);}
            if(!listening){elapsed.stop();level.setProgress(0);}
            setVoiceEnabled(start,!busy);if(offline!=null)setVoiceEnabled(offline,!busy);
            stop.setVisibility(listening||next==VOICE_CONNECTING?View.VISIBLE:View.GONE);
            setVoiceEnabled(stop,listening||next==VOICE_CONNECTING);
            transcript.setEnabled(!busy);
            if(voiceDialog!=null&&voiceDialog.isShowing())voiceDialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(!busy);
            if(next==VOICE_CONNECTING||next==VOICE_PROCESSING)handler.postDelayed(timeout,20000);
        }
        void rms(float db){if(state==VOICE_LISTENING)level.setProgress(Math.round(Math.max(0,Math.min(100,(db+2)*7))));}
        void close(){handler.removeCallbacks(timeout);elapsed.stop();}
    }
    TextView voiceAction(LinearLayout parent,String name,int color,Runnable fn){
        TextView v=text(name,17,WHITE,true);v.setGravity(Gravity.CENTER);v.setPadding(dp(12),dp(15),dp(12),dp(15));v.setBackground(bg(color,9));v.setOnClickListener(w->fn.run());add(parent,v);gap(parent,8);return v;
    }
    void setVoiceEnabled(TextView button,boolean enabled){button.setEnabled(enabled);button.setAlpha(enabled?1f:.45f);}
    void finishVoice(VoiceIndicator indicator){
        if(indicator.state==VOICE_CONNECTING){stopVoice();indicator.show(VOICE_IDLE,"Připojení mikrofonu bylo zrušeno.");return;}
        if(indicator.state!=VOICE_LISTENING)return;
        indicator.show(VOICE_PROCESSING,"Mikrofon je vypnutý. Dokončuji převod řeči na text.");
        try{if(speech!=null)speech.stopListening();else indicator.show(VOICE_DONE,"Text můžete upravit a vložit.");}
        catch(Exception e){stopVoice();indicator.show(VOICE_DONE,"Poslech byl ukončen. Text můžete upravit a vložit.");}
    }
    void showVoiceDialog(boolean permission){
        if(!editMode||isFinishing()||isDestroyed())return;
        stopVoice();
        final EditText destination=voiceTarget==1?ingredients:steps;
        LinearLayout l=column();l.setPadding(dp(18),dp(10),dp(18),dp(6));l.setFocusableInTouchMode(true);
        EditText transcript=new EditText(this);transcript.setTextSize(sp(18));transcript.setMinLines(3);transcript.setGravity(Gravity.TOP|Gravity.START);
        transcript.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        transcript.setHint("Rozpoznaný text můžete opravit nebo zadat klávesnicí.");
        VoiceIndicator indicator=new VoiceIndicator(l,transcript,Build.VERSION.SDK_INT>=31&&SpeechRecognizer.isOnDeviceRecognitionAvailable(this));voiceIndicator=indicator;
        add(l,text("Rozpoznávání zajišťuje hlasová služba telefonu; může používat internet. Pokud nefunguje, zkuste mikrofon na klávesnici.",14,MUTED,false));gap(l,8);
        ScrollView scroll=new ScrollView(this);scroll.addView(l);l.requestFocus();
        AlertDialog a=new AlertDialog.Builder(this).setTitle(voiceTarget==1?"Diktování ingrediencí":"Diktování postupu").setView(scroll)
            .setPositiveButton("Vložit text",null).setNegativeButton("Zrušit",null).create();
        voiceDialog=a;
        a.setOnDismissListener(d->{indicator.close();if(voiceIndicator==indicator){stopVoice();voiceIndicator=null;}if(voiceDialog==a)voiceDialog=null;});
        a.setOnShowListener(d->a.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{String value=transcript.getText().toString().trim();if(value.isEmpty()){transcript.setError("Nejprve nadiktujte nebo napište text.");return;}append(destination,value);a.dismiss();}));
        a.show();
        if(a.getWindow()!=null)a.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        if(permission)startVoice(indicator,false);else indicator.show(VOICE_ERROR,"Mikrofon není povolen. Povolte jej v nastavení aplikace nebo použijte mikrofon klávesnice.");
    }
    void startVoice(VoiceIndicator indicator,boolean local){
        stopVoice();
        if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED){indicator.show(VOICE_ERROR,"Povolte mikrofon v nastavení telefonu nebo použijte hlasové zadávání klávesnice.");return;}
        if(!local&&!SpeechRecognizer.isRecognitionAvailable(this)){indicator.show(VOICE_ERROR,"Hlasová služba není dostupná. Použijte mikrofon klávesnice nebo zkontrolujte hlasové služby v telefonu.");return;}
        final EditText transcript=indicator.transcript;
        final String prefix=transcript.getText().toString().trim();
        try{
            SpeechRecognizer r=local&&Build.VERSION.SDK_INT>=31?SpeechRecognizer.createOnDeviceSpeechRecognizer(this):SpeechRecognizer.createSpeechRecognizer(this);speech=r;
            r.setRecognitionListener(new RecognitionListener(){
                boolean current(){return speech==r&&voiceIndicator==indicator&&voiceDialog!=null&&voiceDialog.isShowing();}
                void display(Bundle b){
                    ArrayList<String> results=b.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if(results!=null&&!results.isEmpty()){String phrase=results.get(0);transcript.setText(prefix.isEmpty()?phrase:prefix+"\n"+phrase);transcript.setSelection(transcript.length());}
                }
                public void onReadyForSpeech(Bundle p){if(current()&&indicator.state==VOICE_CONNECTING)indicator.show(VOICE_LISTENING,"Mluvte česky. Mikrofon poslouchá.");}
                public void onBeginningOfSpeech(){if(current()&&indicator.state!=VOICE_PROCESSING)indicator.show(VOICE_LISTENING,"Mikrofon poslouchá. Ukončete nahrávání tlačítkem nebo domluvte.");}
                public void onRmsChanged(float v){if(current())indicator.rms(v);}
                public void onBufferReceived(byte[] b){}
                public void onEndOfSpeech(){if(current())indicator.show(VOICE_PROCESSING,"Mikrofon je vypnutý. Dokončuji převod řeči na text.");}
                public void onError(int error){if(!current())return;stopVoice();indicator.show(VOICE_ERROR,voiceError(error));}
                public void onResults(Bundle b){if(!current())return;display(b);stopVoice();indicator.show(VOICE_DONE,"Text můžete upravit, doplnit dalším diktováním a vložit.");}
                public void onPartialResults(Bundle b){if(current())display(b);}
                public void onEvent(int type,Bundle b){}
            });
            indicator.show(VOICE_CONNECTING,"Čekám na hlasovou službu. Zatím nemluvte.");r.startListening(speechIntent());
        }catch(Exception e){stopVoice();indicator.show(VOICE_ERROR,"Hlasovou službu se nepodařilo spustit. Zkuste mikrofon na klávesnici.");}
    }
    String voiceError(int error){
        switch(error){
            case SpeechRecognizer.ERROR_AUDIO: return "Mikrofon není dostupný. Zkontrolujte jej a zkuste znovu.";
            case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS: return "Chybí oprávnění k mikrofonu.";
            case SpeechRecognizer.ERROR_NETWORK:case SpeechRecognizer.ERROR_NETWORK_TIMEOUT: return "Hlasová služba nemá připojení. Zkontrolujte internet a zkuste znovu.";
            case SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED:case SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE: return "Čeština není v hlasové službě dostupná. Zkontrolujte jazyk hlasového zadávání nebo použijte mikrofon klávesnice.";
            case SpeechRecognizer.ERROR_NO_MATCH:case SpeechRecognizer.ERROR_SPEECH_TIMEOUT: return "Nepodařilo se rozpoznat řeč. Zkuste mluvit znovu.";
            default: return "Hlasová služba neodpovídá (chyba "+error+"). Zkuste znovu nebo použijte mikrofon klávesnice.";
        }
    }
    @Override protected void onStart(){super.onStart();timerForeground=true;timerHandler.removeCallbacks(timerTick);timerHandler.post(timerTick);}
    @Override protected void onResume(){super.onResume();JSONArray a=KitchenTimers.read(this);for(int i=0;i<a.length();i++){JSONObject t=a.optJSONObject(i);if(t!=null&&"running".equals(t.optString("state")))KitchenTimers.schedule(this,t);}if(timerPage)timersScreen(timerReturn);}
    @Override protected void onNewIntent(Intent i){super.onNewIntent(i);setIntent(i);if(i.getBooleanExtra("openTimers",false)){i.removeExtra("openTimers");if(introShowing){introShowing=false;introHandler.removeCallbacks(finishIntroTask);if(introAnimation!=null){introAnimation.cancel();introAnimation=null;}}if(editMode)toast("Minutka vypršela. Uložte recept a otevřete minutky.");else timersScreen(null);}}
    @Override protected void onStop(){timerForeground=false;timerHandler.removeCallbacks(timerTick);stopTimerPreview();stopReading();stopVoice();if(voiceIndicator!=null)voiceIndicator.show(VOICE_IDLE,"Nahrávání bylo přerušeno. Můžete pokračovat.");super.onStop();}
    @Override protected void onDestroy(){introHandler.removeCallbacks(finishIntroTask);if(introAnimation!=null)introAnimation.cancel();timerHandler.removeCallbacksAndMessages(null);stopTimerPreview();stopReading();if(tts!=null){tts.shutdown();tts=null;}stopVoice();if(voiceIndicator!=null)voiceIndicator.close();super.onDestroy();}
    int originalPortions(JSONObject x){try{return Math.max(0,Integer.parseInt(x.optString("portions")));}catch(Exception e){return 0;}}
    String displayIngredients(JSONObject x){int base=originalPortions(x);if(base>0&&scaledPortions>0&&x.optString("id").equals(scaledId))return RecipeTools.scale(x.optString("ingredients"),(double)scaledPortions/base);return x.optString("ingredients");}
    JSONObject displayRecipe(JSONObject x){try{JSONObject copy=new JSONObject(x.toString());if(scaledPortions>0&&x.optString("id").equals(scaledId)){copy.put("portions",scaledPortions);copy.put("ingredients",displayIngredients(x));}return copy;}catch(Exception e){return x;}}
    void portionDialog(JSONObject x){
        int base=originalPortions(x);if(base<1){new AlertDialog.Builder(this).setTitle("Chybí původní počet porcí").setMessage("Nejdříve zadejte počet porcí v receptu.").setPositiveButton("Upravit recept",(d,w)->edit(x)).setNegativeButton("Zrušit",null).show();return;}
        EditText amount=new EditText(this);amount.setInputType(2);amount.setText(String.valueOf(scaledPortions>0?scaledPortions:base));
        AlertDialog a=new AlertDialog.Builder(this).setTitle("Přepočet porcí").setMessage("Původní recept: "+base+" porcí. Přepočítá se množství na začátku jednotlivých řádků.").setView(amount).setPositiveButton("Přepočítat",null).setNeutralButton("Původní",(d,w)->{scaledPortions=0;detail(x);}).setNegativeButton("Zrušit",null).create();
        a.setOnShowListener(d->a.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{try{int n=Integer.parseInt(amount.getText().toString());if(n<1||n>1000)throw new Exception();scaledId=x.optString("id");scaledPortions=n==base?0:n;a.dismiss();detail(x);}catch(Exception e){amount.setError("Zadejte 1 až 1000 porcí");}}));a.show();
    }
    String dateLabel(long ms){return new java.text.SimpleDateFormat("d. M. yyyy",new Locale("cs","CZ")).format(new Date(ms));}
    void ratingDialog(JSONObject x){
        LinearLayout p=dialogPanel();int rating=Math.min(5,Math.max(0,x.optInt("rating")));
        add(p,text(rating==0?"Dotkněte se hvězdičky pro hodnocení.":"Aktuální hodnocení: "+rating+" / 5",17,INK,false));gap(p,12);
        AlertDialog d=panelDialog("Hodnocení receptu",p);
        LinearLayout stars=row();stars.setGravity(Gravity.CENTER);
        for(int i=1;i<=5;i++){
            final int score=i;Button star=new Button(this);star.setText(i<=rating?"★":"☆");star.setTypeface(null,Typeface.BOLD);star.setTextSize(34);star.setTextColor(i<=rating?0xffab6b12:GREEN);star.setPadding(0,0,0,0);star.setMinWidth(0);star.setMinimumWidth(0);star.setMinHeight(dp(56));star.setBackground(bg(SOFT,8));star.setContentDescription(i+" z 5 hvězdiček");
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,dp(60),1);lp.setMargins(dp(2),dp(2),dp(2),dp(2));stars.addView(star,lp);
            star.setOnClickListener(v->setRating(x,score,d));
        }
        add(p,stars);gap(p,14);
        if(rating>0)leaveAction(p,"ZRUŠIT HODNOCENÍ",BROWN,()->setRating(x,0,d));
        leaveAction(p,"ZAVŘÍT",MUTED,d::dismiss);d.show();
    }
    void setRating(JSONObject x,int score,AlertDialog d){
        int previous=x.optInt("rating",0);
        try{x.put("rating",score);if(save(recipes)){d.dismiss();detail(x);toast(score==0?"Hodnocení zrušeno.":"Hodnocení uloženo: "+score+" / 5");}else x.put("rating",previous);}
        catch(Exception e){toast("Hodnocení se nepodařilo uložit.");}
    }
    void markCooked(JSONObject x){
        try{long now=System.currentTimeMillis();JSONArray h=x.optJSONArray("cookHistory");if(h==null)h=new JSONArray();h.put(now);x.put("cookHistory",h);x.put("lastCooked",now);if(save(recipes)){toast("Zapsáno do historie vaření.");detail(x);}}catch(Exception e){toast("Zápis se nezdařil.");}
    }
    void showHistory(JSONObject x){
        JSONArray h=x.optJSONArray("cookHistory");StringBuilder history=new StringBuilder();if(h!=null)for(int j=h.length()-1;j>=0;j--){long ms=h.optLong(j);if(ms>0)history.append(dateLabel(ms)).append("\n");}
        infoDialog("Historie vaření",history.length()==0?"Zatím nebylo nic zaznamenáno.":history.toString(),"ZAVŘÍT",()->{},null,null);
    }
    void duplicate(JSONObject x){
        try{JSONObject copy=new JSONObject(x.toString());copy.remove("id");copy.remove("createdAt");copy.remove("lastCooked");copy.remove("cookHistory");copy.remove("rating");copy.put("fav",false);copy.put("title",x.optString("title")+" – varianta");edit(copy);toast("Kopie se uloží jako nový recept.");}catch(Exception e){toast("Kopii se nepodařilo vytvořit.");}
    }
    void loadShopping(){try{shopping=new JSONArray(getPreferences(0).getString("shopping","[]"));}catch(Exception ignored){shopping=new JSONArray();}}
    void saveShopping(){getPreferences(0).edit().putString("shopping",shopping.toString()).apply();}
    void addShoppingItem(String label,String recipe){if(label.trim().isEmpty())return;try{JSONObject j=new JSONObject();j.put("text",label.trim());j.put("recipe",recipe);j.put("checked",false);shopping.put(j);}catch(Exception ignored){}}
    void addToShopping(JSONObject x){
        String lines=displayIngredients(x);if(lines.trim().isEmpty()){toast("Recept nemá ingredience.");return;}
        LinearLayout p=dialogPanel();add(p,text("Vyberte suroviny, které chcete nakoupit.",18,INK,false));gap(p,8);
        ArrayList<CheckBox> selections=new ArrayList<>();
        for(String line:lines.split("\\r?\\n"))if(!line.trim().isEmpty()){CheckBox c=new CheckBox(this);c.setText(line.trim());c.setTextColor(INK);c.setTextSize(sp(18));c.setChecked(true);selections.add(c);add(p,c);}
        gap(p,12);AlertDialog d=panelDialog("Přidat suroviny",p);
        leaveAction(p,"PŘIDAT VYBRANÉ SUROVINY",GREEN,()->{int added=0;for(CheckBox c:selections)if(c.isChecked()){addShoppingItem(c.getText().toString(),x.optString("title"));added++;}
            if(added==0){toast("Vyberte alespoň jednu surovinu.");return;}saveShopping();d.dismiss();
            infoDialog("Přidáno do nákupního seznamu","Počet položek: "+added,"OTEVŘÍT SEZNAM",this::shoppingScreen,"ZŮSTAT U RECEPTU",null);
        });
        leaveAction(p,"ZRUŠIT",MUTED,d::dismiss);d.show();
    }
    void addShoppingDialog(){
        LinearLayout p=dialogPanel();add(p,text("Název a množství",16,GREEN,true));EditText e=new EditText(this);e.setHint("Např. 1 kg brambor");e.setTextSize(sp(18));add(p,e);gap(p,12);AlertDialog d=panelDialog("Nová položka",p);
        leaveAction(p,"PŘIDAT DO SEZNAMU",GREEN,()->{String value=e.getText().toString().trim();if(value.isEmpty()){e.setError("Zadejte název položky.");return;}addShoppingItem(value,"");saveShopping();d.dismiss();shoppingScreen();});
        leaveAction(p,"ZRUŠIT",MUTED,d::dismiss);d.show();
    }
    void shoppingScreen(){
        editMode=false;screen("Nákupní seznam",true);getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);add(body,text("Odškrtněte nakoupené položky.",17,MUTED,false));gap(body,8);
        button(body,"＋ Přidat položku",GREEN,this::addShoppingDialog);
        if(shopping.length()==0)add(body,text("Nákupní seznam je prázdný.",18,INK,false));
        for(int i=0;i<shopping.length();i++){JSONObject item=shopping.optJSONObject(i);if(item==null)continue;final int pos=i;
            LinearLayout card=row();card.setPadding(dp(6),dp(6),dp(6),dp(6));card.setBackground(bg(WHITE,9));
            LinearLayout info=column();CheckBox cb=new CheckBox(this);cb.setText(item.optString("text"));cb.setTextSize(sp(18));cb.setTextColor(INK);cb.setChecked(item.optBoolean("checked"));
            cb.setOnCheckedChangeListener((b,on)->{try{item.put("checked",on);saveShopping();}catch(Exception ignored){}});add(info,cb);String src=item.optString("recipe");if(!src.isEmpty())add(info,text(src,13,MUTED,false));card.addView(info,new LinearLayout.LayoutParams(0,-2,1));
            TextView del=text("✕",21,MUTED,true);del.setContentDescription("Odstranit položku");del.setPadding(dp(15),dp(12),dp(15),dp(12));del.setOnClickListener(v->{shopping.remove(pos);saveShopping();shoppingScreen();});card.addView(del);add(body,card);gap(body,6);
        }
        if(shopping.length()>0){button(body,"Odstranit nakoupené",BROWN,()->{JSONArray remaining=new JSONArray();for(int k=0;k<shopping.length();k++){JSONObject j=shopping.optJSONObject(k);if(j!=null&&!j.optBoolean("checked"))remaining.put(j);}shopping=remaining;saveShopping();shoppingScreen();});button(body,"Vyprázdnit seznam",MUTED,()->{LinearLayout p=dialogPanel();add(p,text("Odstraní se všechny položky.",18,INK,false));gap(p,12);AlertDialog d=panelDialog("Vyprázdnit celý seznam?",p);leaveAction(p,"VYPRÁZDNIT",0xffa52b2b,()->{d.dismiss();shopping=new JSONArray();saveShopping();shoppingScreen();});leaveAction(p,"ZRUŠIT",MUTED,d::dismiss);d.show();});}
    }
    void pantryScreen(){
        editMode=false;screen("Co mám doma?",true);add(body,text("Zadejte suroviny oddělené čárkou nebo po řádcích. Recepty se seřadí podle shody.",18,INK,false));gap(body,10);
        EditText stock=field("Suroviny doma",getPreferences(0).getString("pantry",""),true);
        LinearLayout results=column();
        Runnable search=()->{String value=stock.getText().toString().trim();getPreferences(0).edit().putString("pantry",value).apply();results.removeAllViews();
            add(results,text("Orientace podle názvů, nikoli množství. Zkontrolujte i případné další suroviny.",15,MUTED,false));gap(results,8);
            if(value.isEmpty()){add(results,text("Nejdříve napište suroviny.",18,INK,false));return;}
            ArrayList<JSONObject> found=new ArrayList<>();HashMap<JSONObject,PantryMatch.Result> matches=new HashMap<>();
            for(int i=0;i<recipes.length();i++){JSONObject x=recipes.optJSONObject(i);if(x==null)continue;PantryMatch.Result r=PantryMatch.compare(x.optString("ingredients"),value);if(!r.have.isEmpty()){found.add(x);matches.put(x,r);}}
            found.sort((a,b)->{int cmp=Double.compare(matches.get(b).ratio(),matches.get(a).ratio());return cmp!=0?cmp:Integer.compare(matches.get(b).have.size(),matches.get(a).have.size());});
            if(found.isEmpty())add(results,text("Žádný uložený recept nemá shodu.",18,INK,false));
            int suitable=0;for(JSONObject x:found)if(matches.get(x).ratio()>=0.5)suitable++;
            if(suitable<3)apetitSuggestion(results,value);
            for(JSONObject x:found){PantryMatch.Result r=matches.get(x);LinearLayout card=column();card.setPadding(dp(12),dp(12),dp(12),dp(12));card.setBackground(bg(WHITE,9));
                add(card,text(x.optString("title"),21,INK,true));add(card,text("Shoda: "+r.have.size()+" z "+r.count()+" řádků ("+Math.round(r.ratio()*100)+" %)",17,GREEN,true));
                if(!r.missing.isEmpty())add(card,text("Neodpovídá: "+String.join(", ",r.missing),15,MUTED,false));else add(card,text("Všechny řádky mají shodu – ověřte množství.",15,GREEN,false));
                button(card,"Otevřít recept",GREEN,()->detail(x));add(results,card);gap(results,8);}
        };
        button(body,"Najít recepty",GREEN,search);button(body,"Vymazat suroviny",MUTED,()->{stock.setText("");search.run();});add(body,results);if(!stock.getText().toString().trim().isEmpty())search.run();
    }
    void apetitSuggestion(LinearLayout results,String inventory){
        LinearLayout p=column();p.setPadding(dp(12),dp(12),dp(12),dp(8));p.setBackground(bg(SOFT,10));
        add(p,text("Inspirace z Apetit Online",20,GREEN,true));gap(p,6);
        add(p,text("Málo vhodných vlastních receptů. Vyhledejte recepty podle zadaných surovin na Apetitu. Výsledky se otevřou v prohlížeči a mohou potřebovat další suroviny.",16,INK,false));gap(p,8);
        button(p,"Vyhledat všechny suroviny na Apetitu",GREEN,()->open(ApetitSearch.url(inventory)));
        // A broad secondary query is useful when requiring all ingredients yields few results.
        String first=ApetitSearch.first(inventory);
        if(!first.isEmpty()&&!first.equals(inventory.trim()))button(p,"Hledat jen: "+first,BROWN,()->open(ApetitSearch.url(first)));
        button(p,"Pokročilé vyhledávání na Apetit Online",MUTED,()->open("https://www.apetitonline.cz/vyhledavani"));
        add(results,p);gap(results,12);
    }
    android.media.Ringtone timerPreview;
    final Runnable stopTimerPreviewTask=this::stopTimerPreview;
    void stopTimerPreview(){
        timerHandler.removeCallbacks(stopTimerPreviewTask);if(timerPreview!=null){try{timerPreview.stop();}catch(Exception ignored){}timerPreview=null;}
    }
    void previewTimerSound(int index){
        stopTimerPreview();
        try{timerPreview=android.media.RingtoneManager.getRingtone(this,KitchenTimers.soundUri(index));if(timerPreview==null){toast("Zvuk není v telefonu dostupný.");return;}timerPreview.setAudioAttributes(new android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_ALARM).build());timerPreview.setLooping(false);timerPreview.play();timerHandler.postDelayed(stopTimerPreviewTask,4000);}
        catch(Exception e){toast("Zvuk není možné přehrát.");}
    }
    void timersScreen(Runnable back){
        editMode=false;screen("Kuchyňské minutky",true);getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        timerPage=true;timerReturn=back;
        button(body,"＋ Nastavit minutku",GREEN,this::timerDialog);
        if(!KitchenTimers.notifications(this))button(body,"Povolit upozornění minutek",BROWN,this::notificationSettings);
        if(!KitchenTimers.exact(this))button(body,"Povolit přesné minutky",BROWN,()->{try{startActivity(new Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,Uri.parse("package:"+getPackageName())));}catch(Exception e){toast("Přesné budíky nejsou dostupné.");}});
        add(body,text("Minutky běží souběžně. Pro upozornění mimo aplikaci povolte oznámení a přesné budíky.",15,MUTED,false));gap(body,10);
        timerCards=column();add(body,timerCards);renderTimers();
        if(back!=null)button(body,"Zpět k vaření",GREEN,back);
    }
    void notificationSettings(){
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED&&!getPreferences(0).getBoolean("askedTimerNotifications",false)){getPreferences(0).edit().putBoolean("askedTimerNotifications",true).apply();requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},109);return;}
        try{startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName()));}catch(Exception e){toast("Upozornění povolte v nastavení telefonu.");}
    }
    void timerDialog(){
        LinearLayout p=dialogPanel();add(p,text("Název minutky",16,GREEN,true));EditText name=new EditText(this);name.setSingleLine(true);name.setHint("Např. Maso, příloha, trouba");add(p,name);
        add(p,text("Minuty",16,GREEN,true));EditText minutes=new EditText(this);minutes.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);minutes.setText("10");add(p,minutes);gap(p,8);
        add(p,text("Sekundy (0–59)",16,GREEN,true));EditText seconds=new EditText(this);seconds.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);seconds.setText("0");add(p,seconds);gap(p,8);
        LinearLayout quick=row();for(int n:new int[]{5,10,15,30})small(quick,n+" min",()->{minutes.setText(String.valueOf(n));seconds.setText("0");});add(p,quick);gap(p,12);
        add(p,text("Zvuk při dokončení",16,GREEN,true));gap(p,5);
        RadioGroup sounds=new RadioGroup(this);sounds.setOrientation(RadioGroup.VERTICAL);
        for(int i=0;i<KitchenTimers.SOUND_NAMES.length;i++){RadioButton choice=new RadioButton(this);choice.setId(1000+i);choice.setText(KitchenTimers.SOUND_NAMES[i]);choice.setTextSize(sp(17));choice.setTextColor(INK);choice.setMinHeight(dp(48));sounds.addView(choice);}
        sounds.check(1000+KitchenTimers.defaultSound(this));add(p,sounds);
        button(p,"▶ Přehrát ukázku",BROWN,()->previewTimerSound(KitchenTimers.soundIndex(sounds.getCheckedRadioButtonId()-1000)));gap(p,6);
        add(p,text("Zvuky vycházejí z nastavení telefonu; hlasitost a oznámení se řídí Androidem.",14,MUTED,false));gap(p,8);
        AlertDialog d=panelDialog("Nastavit minutku",p);d.setOnDismissListener(dialog->stopTimerPreview());
        leaveAction(p,"SPUSTIT MINUTKU",GREEN,()->{try{long m=Long.parseLong(minutes.getText().toString()),sec=Long.parseLong(seconds.getText().toString());if(m<0||m>1440||sec<0||sec>59||m*60+sec<1||m*60+sec>86400)throw new IllegalArgumentException();String label=name.getText().toString().trim();if(label.isEmpty())label="Minutka";int sound=KitchenTimers.soundIndex(sounds.getCheckedRadioButtonId()-1000);KitchenTimers.add(this,label,(m*60+sec)*1000,sound);KitchenTimers.setDefaultSound(this,sound);d.dismiss();renderTimers();if(!KitchenTimers.notifications(this))toast("Mimo aplikaci nemusí minutka upozornit, dokud nepovolíte oznámení.");}catch(Exception e){minutes.setError("Zadejte platnou dobu od 1 s do 24 h.");}});
        leaveAction(p,"ZRUŠIT",MUTED,d::dismiss);d.show();
    }
    String timerTime(long millis){long s=(Math.max(0,millis)+999)/1000;return s>=3600?String.format(Locale.ROOT,"%d:%02d:%02d",s/3600,s/60%60,s%60):String.format(Locale.ROOT,"%02d:%02d",s/60,s%60);}
    void renderTimers(){
        if(!timerPage||timerCards==null)return;timerCards.removeAllViews();timerClocks.clear();timerStates.clear();
        JSONArray a=KitchenTimers.read(this);if(a.length()==0)add(timerCards,text("Žádné aktivní minutky.",18,INK,false));
        for(int i=0;i<a.length();i++){JSONObject t=a.optJSONObject(i);if(t==null)continue;String id=t.optString("id"),state=t.optString("state");timerStates.put(id,state);
            LinearLayout card=column();card.setBackground(bg(WHITE,10));card.setPadding(dp(12),dp(12),dp(12),dp(12));add(card,text(t.optString("name"),22,INK,true));
            TextView clock=text(timerTime(KitchenTimers.remaining(t,System.currentTimeMillis())),38,"done".equals(state)?0xffb71c1c:GREEN,true);add(card,clock);timerClocks.put(id,clock);
            add(card,text("done".equals(state)?"HOTOVO":"paused".equals(state)?"POZASTAVENO":"BĚŽÍ",16,"done".equals(state)?0xffb71c1c:MUTED,true));add(card,text("Zvuk: "+KitchenTimers.SOUND_NAMES[KitchenTimers.soundIndex(t.optInt("sound",0))],14,MUTED,false));gap(card,8);
            LinearLayout actions=row();
            if("running".equals(state))small(actions,"Pozastavit",()->{KitchenTimers.pause(this,id);renderTimers();});
            else if("paused".equals(state))small(actions,"Pokračovat",()->{KitchenTimers.resume(this,id);renderTimers();});
            small(actions,"Odstranit",()->{KitchenTimers.remove(this,id);renderTimers();});add(card,actions);add(timerCards,card);gap(timerCards,10);}
    }
    void announceTimer(String label,int sound){
        toast("Minutka vypršela: "+label);
        if(!KitchenTimers.notifications(this))previewTimerSound(sound);
    }
    void tickTimers(){
        JSONArray a=KitchenTimers.read(this);boolean redraw=false;int count=0;HashSet<String> live=new HashSet<>();
        for(int i=0;i<a.length();i++){JSONObject t=a.optJSONObject(i);if(t==null)continue;String id=t.optString("id"),state=t.optString("state");count++;live.add(id);String previous=observedTimerStates.get(id);
            if("running".equals(state)&&KitchenTimers.remaining(t,System.currentTimeMillis())==0){if(KitchenTimers.finish(this,id)){announceTimer(t.optString("name"),t.optInt("sound",0));state="done";}redraw=true;}
            else if("done".equals(state)&&"running".equals(previous))announceTimer(t.optString("name"),t.optInt("sound",0));
            observedTimerStates.put(id,state);
            if(timerPage){if(!state.equals(timerStates.get(id)))redraw=true;TextView v=timerClocks.get(id);if(v!=null)v.setText(timerTime(KitchenTimers.remaining(t,System.currentTimeMillis())));}
        }
        observedTimerStates.keySet().retainAll(live);
        if(timerPage&&(redraw||count!=timerStates.size()))renderTimers();
    }
    Spinner unitSpinner(String label,String[] values,int defaultSelection){
        add(body,text(label,16,GREEN,true));Spinner spinner=new Spinner(this,Spinner.MODE_DROPDOWN);
        setUnitChoices(spinner,values,defaultSelection);spinner.setBackgroundTintList(android.content.res.ColorStateList.valueOf(GREEN));
        LinearLayout wrap=column();wrap.setBackground(bg(WHITE,8));wrap.setPadding(dp(7),dp(4),dp(7),dp(4));add(wrap,spinner);add(body,wrap);gap(body,12);return spinner;
    }
    void setUnitChoices(Spinner spinner,String[] values,int selected){
        ArrayAdapter<String> a=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,values){
            @Override public View getView(int position,View convertView,ViewGroup parent){TextView v=(TextView)super.getView(position,convertView,parent);v.setTextSize(sp(18));v.setTextColor(INK);v.setPadding(dp(10),dp(12),dp(8),dp(12));return v;}
            @Override public View getDropDownView(int position,View convertView,ViewGroup parent){TextView v=(TextView)super.getDropDownView(position,convertView,parent);v.setTextSize(sp(18));v.setTextColor(INK);v.setPadding(dp(12),dp(12),dp(12),dp(12));return v;}
        };
        a.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);spinner.setAdapter(a);spinner.setSelection(selected);
    }
    void unitScreen(){
        editMode=false;screen("Převod jednotek",true);
        Spinner category=unitSpinner("Kategorie",RecipeTools.UNIT_CATEGORIES,0);
        EditText amount=field("Množství","100",false);
        amount.setInputType(android.text.InputType.TYPE_CLASS_NUMBER|android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL|android.text.InputType.TYPE_NUMBER_FLAG_SIGNED);
        Spinner from=unitSpinner("Z jednotky",RecipeTools.CATEGORY_UNITS[0],1),to=unitSpinner("Na jednotku",RecipeTools.CATEGORY_UNITS[0],2);
        TextView result=text("",24,GREEN,true);result.setPadding(dp(12),dp(16),dp(12),dp(16));result.setBackground(bg(SOFT,8));add(body,result);gap(body,12);
        Runnable calculate=()->{try{int cat=category.getSelectedItemPosition();double a=RecipeTools.number(amount.getText().toString());double b=RecipeTools.convertCategory(a,cat,from.getSelectedItemPosition(),to.getSelectedItemPosition());result.setText(RecipeTools.formatConversion(a)+" "+from.getSelectedItem()+" = "+RecipeTools.formatConversion(b)+" "+to.getSelectedItem());}catch(Exception e){result.setText("Zadejte platné množství.");}};
        button(body,"Přepočítat",GREEN,calculate);button(body,"⇄ Prohodit jednotky",BROWN,()->{int f=from.getSelectedItemPosition(),t=to.getSelectedItemPosition();from.setSelection(t);to.setSelection(f);calculate.run();});
        TextView hint=text(RecipeTools.CATEGORY_NOTES[0],16,MUTED,false);add(body,hint);
        category.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){
            public void onItemSelected(AdapterView<?> parent,View view,int cat,long id){int f=cat==0?1:0;setUnitChoices(from,RecipeTools.CATEGORY_UNITS[cat],f);setUnitChoices(to,RecipeTools.CATEGORY_UNITS[cat],f+1);hint.setText(RecipeTools.CATEGORY_NOTES[cat]);calculate.run();}
            public void onNothingSelected(AdapterView<?> parent){}
        });
        android.widget.AdapterView.OnItemSelectedListener changed=new android.widget.AdapterView.OnItemSelectedListener(){public void onItemSelected(AdapterView<?> parent,View view,int pos,long id){calculate.run();}public void onNothingSelected(AdapterView<?> parent){}};
        from.setOnItemSelectedListener(changed);to.setOnItemSelectedListener(changed);
        amount.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){calculate.run();}public void afterTextChanged(Editable e){}});
        calculate.run();
    }
    void fontSettings(){
        add(body,text("Velikost písma",21,GREEN,true));gap(body,6);
        for(int k=0;k<FONT_LABELS.length;k++){final int choice=k;TextView v=text((fontSize==k?"✓  ":"○  ")+FONT_LABELS[k],18+k*3,INK,true);v.setBackground(bg(fontSize==k?SOFT:WHITE,8));v.setPadding(dp(12),dp(12),dp(12),dp(12));v.setOnClickListener(w->{fontSize=choice;getPreferences(0).edit().putInt("fontSize",choice).apply();settings();});add(body,v);gap(body,6);}
        gap(body,10);
    }
    void displaySettings(){
        add(body,text("Displej při vaření",21,GREEN,true));gap(body,6);
        Switch toggle=new Switch(this);toggle.setText("Nevypínat podsvětlení při zobrazeném receptu");toggle.setTextSize(sp(18));toggle.setTextColor(INK);toggle.setPadding(dp(12),dp(10),dp(12),dp(10));toggle.setBackground(bg(WHITE,8));toggle.setChecked(keepRecipeScreenOn());
        toggle.setOnCheckedChangeListener((b,on)->getPreferences(0).edit().putBoolean("keepRecipeScreenOn",on).apply());add(body,toggle);gap(body,6);
        add(body,text("Platí pro detail receptu a fotografii originálu. Režim vaření zůstává rozsvícený vždy. Mimo recept se displej vypíná podle nastavení telefonu.",15,MUTED,false));gap(body,16);
    }
    void settings(){aboutOpen=false;editMode=false;screen("Nastavení",true);paletteSettings();fontSettings();displaySettings();section("Jednoduchý režim","Velká tlačítka na hlavní obrazovce pro nejdůležitější funkce.");button(body,simpleMode()?"✓ Jednoduchý režim – vypnout":"Zapnout jednoduchý režim",GREEN,()->{getPreferences(0).edit().putBoolean("simpleMode",!simpleMode()).apply();simpleBrowse=false;settings();});section("Zálohování","Záloha zahrnuje recepty i fotografie. Uložte ji mimo telefon pro případ ztráty zařízení.");button(body,"Vytvořit ZIP zálohu",GREEN,()->createDoc(BACKUP,"application/zip","Carbolova-kucharka-zaloha.zip"));button(body,"Obnovit ze ZIP zálohy",BROWN,()->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,RESTORE);});button(body,"Export celé kuchařky do PDF",GREEN,()->{ArrayList<JSONObject>a=new ArrayList<>();for(int i=0;i<recipes.length();i++)a.add(recipes.optJSONObject(i));exportPdf(a);});section("Aktualizace","Verze "+version());button(body,"Zkontrolovat aktualizace",GREEN,()->checkUpdate(true));button(body,"GitHub – vydané verze",BROWN,()->open(REPO+"/releases"));button(body,"O aplikaci",GREEN,this::aboutScreen);add(body,text("Carbolova kuchařka · Vánoce 2026",15,GREEN,true));}
    void aboutScreen(){
        editMode=false;aboutOpen=true;screen("O aplikaci",true);
        add(body,text("Carbolova kuchařka",25,GREEN,true));add(body,text("Verze "+version()+" · Vánoce 2026",16,MUTED,false));gap(body,12);
        section("Pro našeho dědečka","Rodinné recepty, kuchařské nápady a vzpomínky na jednom místě.");
        section("Recepty","• Vytváření, úprava, kopírování a mazání receptů.\n• Ingredience, postup, porce, doba přípravy, poznámky a zdroj.\n• Kategorie s možností přidat vlastní.\n• Fotografie jídla i původního receptu.\n• Zvětšení fotografie originálu dvěma prsty, dvojitým klepnutím nebo tlačítky.");
        section("Snadné zadávání","• Fotografování nebo načtení receptu z galerie.\n• Rozpoznání textu z fotografie a rozdělení na ingredience a postup.\n• Experimentální režim pro rukopis se zvýrazněním inkoustu a ruční kontrolou výsledku.\n• Ruční přepis přes Google Lens nebo ChatGPT: sdílení nebo uložení fotografie a vložení zkopírovaného textu.\n• Import z webu a vložení zkopírovaného textu.\n• Diktování ingrediencí a postupu v češtině (podle dostupnosti hlasové služby telefonu).");
        section("Organizace","• Vyhledávání podle názvu či surovin bez ohledu na diakritiku.\n• Filtrování kategorií a oblíbených receptů.\n• Hodnocení kliknutím na 1–5 vodorovných hvězdiček a řazení.\n• Náhodný výběr receptu a historie vaření.");
        section("Pomoc při vaření","• Přepočet ingrediencí podle počtu porcí.\n• Režim vaření s odškrtáváním ingrediencí, velkým písmem a zapnutou obrazovkou.\n• Volitelné nevypínání displeje v detailu receptu.\n• Více souběžných kuchyňských minutek s pojmenováním, výběrem ze tří systémových zvuků a upozorněním.\n• Předčítání receptu v češtině.\n• Co mám doma? Vyhledávání podle surovin a nabídka externího vyhledávání receptů na Apetitu.\n• Nákupní seznam z receptu i s vlastními položkami.\n• Převod hmotnosti, objemu, teploty, času a délky.");
        section("Vzhled, export a záloha","• Tři barevné motivy a tři velikosti písma.\n• Jednoduchý režim hlavní obrazovky.\n• Sdílení receptu jako text nebo PDF.\n• PDF jednotlivých receptů i celé kuchařky s fotografiemi a logem.\n• ZIP záloha receptů, fotografií a nákupního seznamu a možnost obnovy.\n• Kontrola a nabídka aktualizací z GitHubu.");
        button(body,"Zpět do nastavení",GREEN,this::settings);
    }
    void createDoc(int code,String mime,String name){Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType(mime);i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,name);startActivityForResult(i,code);}
    static String read(InputStream is,int max)throws IOException{ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;while((n=is.read(buf))!=-1){if(out.size()+n>max)throw new IOException("Too large");out.write(buf,0,n);}return out.toString("UTF-8");}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(result!=RESULT_OK)return;Uri u=data==null?null:data.getData();try{if(request==PHOTO&&u!=null&&editMode)receiveImage(u);else if(request==CAMERA&&cameraFile!=null&&editMode)receiveImage(Uri.fromFile(cameraFile));else if(request==SAVE_ORIGINAL&&u!=null&&editMode&&!original.isEmpty()){try(OutputStream out=getContentResolver().openOutputStream(u)){if(out==null)throw new IOException();out.write(android.util.Base64.decode(original,android.util.Base64.DEFAULT));}toast("Fotografie uložena.");}else if(request==BACKUP&&u!=null){try(ZipOutputStream z=new ZipOutputStream(getContentResolver().openOutputStream(u))){z.putNextEntry(new ZipEntry("recipes.json"));z.write(recipes.toString().getBytes(StandardCharsets.UTF_8));z.closeEntry();z.putNextEntry(new ZipEntry("shopping.json"));z.write(shopping.toString().getBytes(StandardCharsets.UTF_8));z.closeEntry();}toast("Záloha vytvořena.");}else if(request==RESTORE&&u!=null){JSONArray dataSet=null,shoppingSet=null;try(ZipInputStream z=new ZipInputStream(getContentResolver().openInputStream(u))){ZipEntry entry;while((entry=z.getNextEntry())!=null){if(entry.getName().equals("recipes.json")){dataSet=new JSONArray(read(z,80*1024*1024));}else if(entry.getName().equals("shopping.json")){shoppingSet=new JSONArray(read(z,2*1024*1024));}}}if(dataSet==null)throw new IOException();for(int j=0;j<dataSet.length();j++){JSONObject r=dataSet.optJSONObject(j);if(r==null||r.optString("id").isEmpty()||r.optString("title").isEmpty())throw new IOException();}final JSONArray restored=dataSet;final JSONArray restoredShopping=shoppingSet;new AlertDialog.Builder(this).setTitle("Obnovit "+restored.length()+" receptů?").setMessage("Stávající recepty budou nahrazeny obsahem zálohy.").setPositiveButton("Nahradit",(d,w)->{if(save(restored)){if(restoredShopping!=null){shopping=restoredShopping;saveShopping();}toast("Obnoveno.");home();}}).setNegativeButton("Zrušit",null).show();}else if(request==VOICE&&data!=null&&editMode){ArrayList<String> spoken=data.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS);if(spoken!=null&&!spoken.isEmpty()){String phrase=spoken.get(0);append(voiceTarget==1?ingredients:steps,phrase);toast("Text vložen – zkontrolujte jej.");}}
        else if(request==PDF&&u!=null&&pdfItems!=null){try(OutputStream out=getContentResolver().openOutputStream(u)){writePdf(out,pdfItems);}toast("PDF uloženo.");}}
        catch(Exception e){toast("Operace se nezdařila. Zkontrolujte soubor a místo v úložišti.");}}
    void exportPdf(ArrayList<JSONObject> a){if(a.isEmpty()){toast("Nejsou žádné recepty.");return;}pdfItems=a;createDoc(PDF,"application/pdf",a.size()==1?a.get(0).optString("title").replaceAll("[/\\\\:*?\"<>|]","-")+".pdf":"Carbolova-kucharka.pdf");}
    void pdfHeader(Canvas c,Bitmap logo,int page){
        Paint a=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);a.setColor(GREEN);a.setTextSize(20);a.setTypeface(Typeface.DEFAULT_BOLD);
        c.drawBitmap(logo,null,new Rect(48,24,90,66),a);c.drawText("Carbolova kuchařka",104,50,a);
        a.setStrokeWidth(1);c.drawLine(48,75,547,75,a);a.setTextSize(10);c.drawText("Carbolova kuchařka",48,818,a);c.drawText(String.valueOf(page),530,818,a);
    }
    void writePdf(OutputStream out,ArrayList<JSONObject> items)throws IOException{
        PdfDocument doc=new PdfDocument();
        try{
            int page=0;Bitmap logo=BitmapFactory.decodeResource(getResources(),R.drawable.mascot);
            if(items.size()>1){
                PdfDocument.Page cover=doc.startPage(new PdfDocument.PageInfo.Builder(595,842,++page).create());Canvas c=cover.getCanvas();
                Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);p.setColor(CREAM);c.drawRect(0,0,595,842,p);
                c.drawBitmap(logo,null,new Rect(203,134,392,323),p);p.setColor(GREEN);p.setTextAlign(Paint.Align.CENTER);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(32);c.drawText("Carbolova kuchařka",297,385,p);p.setTypeface(Typeface.DEFAULT);p.setTextSize(19);c.drawText("Rodinná sbírka receptů",297,423,p);p.setTextSize(15);c.drawText(items.size()+" receptů  •  "+dateLabel(System.currentTimeMillis()),297,463,p);p.setTextSize(11);c.drawText("S láskou od rodiny",297,760,p);doc.finishPage(cover);
            }
            for(JSONObject x:items){
                if(x==null)continue;
                Bitmap photo=bitmap(x.optString("food"));if(photo==null)photo=bitmap(x.optString("original"));
                String content=x.optString("title")+"\n"+x.optString("category")+"  •  "+x.optString("portions")+" porcí  •  "+x.optString("minutes")+" min"+(x.optInt("rating")>0?"  •  Hodnocení "+x.optInt("rating")+"/5":"")+"\n\nINGREDIENCE\n"+x.optString("ingredients")+"\n\nPOSTUP PŘÍPRAVY\n"+x.optString("steps")+(x.optString("notes").isEmpty()?"":"\n\nPOZNÁMKY\n"+x.optString("notes"))+(x.optString("source").isEmpty()?"":"\n\nZDROJ\n"+x.optString("source"));
                SpannableString styled=new SpannableString(content);int titleEnd=content.indexOf('\n');if(titleEnd>0){styled.setSpan(new android.text.style.StyleSpan(Typeface.BOLD),0,titleEnd,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);styled.setSpan(new android.text.style.AbsoluteSizeSpan(24),0,titleEnd,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);}
                for(String label:new String[]{"INGREDIENCE","POSTUP PŘÍPRAVY","POZNÁMKY","ZDROJ"}){int idx=content.indexOf("\n"+label+"\n");if(idx>=0){styled.setSpan(new android.text.style.StyleSpan(Typeface.BOLD),idx+1,idx+1+label.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);styled.setSpan(new android.text.style.ForegroundColorSpan(GREEN),idx+1,idx+1+label.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);}}
                TextPaint p=new TextPaint(Paint.ANTI_ALIAS_FLAG);p.setColor(INK);p.setTextSize(14);StaticLayout layout=StaticLayout.Builder.obtain(styled,0,styled.length(),p,495).setLineSpacing(3,1).build();
                int offset=0;
                while(offset<layout.getHeight()){
                    PdfDocument.Page pg=doc.startPage(new PdfDocument.PageInfo.Builder(595,842,++page).create());Canvas c=pg.getCanvas();pdfHeader(c,logo,page);int top=90;
                    if(offset==0&&photo!=null){float ratio=Math.min(495f/photo.getWidth(),200f/photo.getHeight());int w=Math.max(1,Math.round(photo.getWidth()*ratio)),h=Math.max(1,Math.round(photo.getHeight()*ratio));int left=(595-w)/2;Paint pic=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);c.drawBitmap(photo,null,new Rect(left,top,left+w,top+h),pic);top+=h+14;}
                    int room=798-top;int startLine=layout.getLineForVertical(offset),endLine=startLine;
                    while(endLine<layout.getLineCount()&&layout.getLineBottom(endLine)-offset<=room)endLine++;
                    int next=endLine==startLine?layout.getLineBottom(startLine):layout.getLineBottom(endLine-1);
                    c.save();c.clipRect(48,top,547,top+next-offset);c.translate(48,top-offset);layout.draw(c);c.restore();doc.finishPage(pg);offset=next;
                }
            }
            doc.writeTo(out);
        }finally{doc.close();}
    }
    String version(){try{return getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(Exception e){return "1.0.9";}}
    int compare(String a,String b){String[] aa=a.replaceFirst("^v","").split("\\."),bb=b.replaceFirst("^v","").split("\\.");for(int i=0;i<Math.max(aa.length,bb.length);i++){int x=i<aa.length?Integer.parseInt(aa[i]):0,y=i<bb.length?Integer.parseInt(bb[i]):0;if(x!=y)return Integer.compare(x,y);}return 0;}
    void checkUpdate(boolean explicit){if(updateChecking)return;updateChecking=true;new Thread(()->{try{HttpURLConnection conn=(HttpURLConnection)new URL(API).openConnection();conn.setConnectTimeout(6000);conn.setReadTimeout(6000);conn.setRequestProperty("Accept","application/vnd.github+json");JSONObject data;try(InputStream in=conn.getInputStream()){data=new JSONObject(read(in,1024*1024));}finally{conn.disconnect();}String tag=data.optString("tag_name");String link="";JSONArray assets=data.optJSONArray("assets");if(assets!=null)for(int i=0;i<assets.length();i++){JSONObject a=assets.optJSONObject(i);if(a!=null&&a.optString("name").equals("Carbolova-kucharka.apk"))link=a.optString("browser_download_url");}final String download=link;boolean newer=compare(tag,version())>0;runOnUiThread(()->{updateChecking=false;if(isFinishing())return;if(newer&&download.startsWith(REPO+"/releases/download/"))new AlertDialog.Builder(this).setTitle("Nová verze "+tag).setMessage("Je dostupná aktualizace. Stažené APK nainstalujte jako aktualizaci. Vaše recepty zůstanou v aplikaci.").setPositiveButton("Stáhnout APK",(d,w)->open(download)).setNegativeButton("Později",null).show();else if(explicit)toast(newer?"Nová verze zatím nemá APK.":"Máte aktuální verzi.");});}catch(Exception e){runOnUiThread(()->{updateChecking=false;if(explicit)toast("Aktualizaci se nepodařilo ověřit.");});}}).start();}
    void open(String url){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){toast("Odkaz se nepodařilo otevřít.");}}
    void leaveAction(LinearLayout panel,String label,int color,Runnable action){
        Button b=new Button(this);b.setText(label);b.setTextSize(sp(17));b.setTypeface(null,Typeface.BOLD);b.setTextColor(WHITE);b.setAllCaps(false);b.setGravity(Gravity.CENTER);b.setPadding(dp(12),dp(15),dp(12),dp(15));b.setBackground(bg(color,9));b.setOnClickListener(v->action.run());add(panel,b);gap(panel,8);
    }
    void confirmLeave(){
        LinearLayout panel=column();panel.setPadding(dp(18),dp(8),dp(18),dp(12));
        add(panel,text("Chcete uložit recept před odchodem?",18,INK,false));gap(panel,14);
        ScrollView scroll=new ScrollView(this);scroll.addView(panel);
        AlertDialog d=new AlertDialog.Builder(this).setTitle("Opustit úpravy?").setView(scroll).create();
        leaveAction(panel,"ULOŽIT",GREEN,()->{d.dismiss();saveDraft(true);});
        leaveAction(panel,"POKRAČOVAT V ÚPRAVÁCH",BROWN,d::dismiss);
        leaveAction(panel,"OPUSTIT BEZ ULOŽENÍ",0xffa52b2b,()->{d.dismiss();clearDraftState();home();});
        d.show();
    }
    @Override public void onBackPressed(){if(introShowing)finishIntro();else if(aboutOpen)settings();else if(editMode)confirmLeave();else if(timerPage&&timerReturn!=null){Runnable back=timerReturn;back.run();}else if(simpleMode()&&simpleBrowse&&recipeListScreen){simpleBrowse=false;home();}else home();}
}
