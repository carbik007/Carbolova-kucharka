package cz.carbol.kucharka;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.graphics.drawable.GradientDrawable;
import android.graphics.pdf.PdfDocument;
import android.net.Uri;
import android.os.*;
import android.provider.MediaStore;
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
    int paletteIndex=0;
    void applyPalette(int index){
        paletteIndex=(index>=0&&index<PALETTES.length)?index:0;
        int[] p=PALETTES[paletteIndex];CREAM=p[0];GREEN=p[1];BROWN=p[2];INK=p[3];SOFT=p[4];MUTED=p[5];
        int style=paletteIndex==1?R.style.AppThemeWine:paletteIndex==2?R.style.AppThemeBlue:R.style.AppTheme;
        getTheme().applyStyle(style,true);
        getWindow().setStatusBarColor(CREAM);getWindow().setNavigationBarColor(GREEN);
    }
    static final int PHOTO=101, CAMERA=102, BACKUP=103, RESTORE=104, PDF=105;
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
    CountDownTimer timer;
    @Override public void onCreate(Bundle b){super.onCreate(b); applyPalette(getPreferences(0).getInt("palette",0)); load(); if (b!=null && b.containsKey("draft")) { try{edit(new JSONObject(b.getString("draft")));captureOriginal=b.getBoolean("captureOriginal",true);String p=b.getString("cameraFile");if(p!=null)cameraFile=new File(p);}catch(Exception e){home();} }else home(); checkUpdate(false);
        if(!getPreferences(0).getBoolean("welcome",false)){
            new AlertDialog.Builder(this).setTitle("Pro našeho dědečka").setIcon(R.drawable.mascot).setMessage("Aby se všechny dobré recepty, kuchařské nápady a tajemství naší rodiny uchovaly i pro další generace.\n\nS láskou, Vánoce 2026").setPositiveButton("Otevřít kuchařku",(d,w)->getPreferences(0).edit().putBoolean("welcome",true).apply()).show();
        }
    }
    @Override protected void onSaveInstanceState(Bundle b){super.onSaveInstanceState(b);if(editMode){b.putString("draft",draft().toString());b.putBoolean("captureOriginal",captureOriginal);if(cameraFile!=null)b.putString("cameraFile",cameraFile.getAbsolutePath());}}
    int dp(int d){return Math.round(d*getResources().getDisplayMetrics().density);}
    GradientDrawable bg(int color,int radius){GradientDrawable g=new GradientDrawable();g.setColor(color);g.setCornerRadius(dp(radius));return g;}
    LinearLayout column(){LinearLayout a=new LinearLayout(this);a.setOrientation(1);return a;}
    LinearLayout row(){LinearLayout a=new LinearLayout(this);a.setOrientation(0);a.setGravity(Gravity.CENTER_VERTICAL);return a;}
    TextView text(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(null,Typeface.BOLD);return t;}
    void gap(LinearLayout l,int n){View v=new View(this);l.addView(v,new LinearLayout.LayoutParams(1,dp(n)));}
    void add(LinearLayout l,View v){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(-1,-2);l.addView(v,p);}
    void button(LinearLayout l,String s,int color,Runnable f){TextView v=text(s,17,WHITE,true);v.setGravity(Gravity.CENTER);v.setPadding(dp(12),dp(15),dp(12),dp(15));v.setBackground(bg(color,9));v.setOnClickListener(x->f.run());add(l,v);gap(l,8);}
    void small(LinearLayout l,String s,Runnable f){TextView v=text(s,15,GREEN,true);v.setGravity(Gravity.CENTER);v.setPadding(dp(8),dp(12),dp(8),dp(12));v.setBackground(bg(SOFT,8));LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(0,-2,1);p.setMargins(dp(2),dp(2),dp(2),dp(2));l.addView(v,p);v.setOnClickListener(x->f.run());}
    void screen(String label, boolean back){
        root=column(); root.setBackgroundColor(CREAM);setContentView(root);
        LinearLayout header=row();header.setPadding(dp(14),dp(9),dp(14),dp(9));header.setBackgroundColor(GREEN);
        if(back){TextView b=text("‹",32,WHITE,true);b.setPadding(dp(4),0,dp(14),0);b.setContentDescription("Zpět");b.setOnClickListener(v->onBackPressed());header.addView(b);}
        ImageView logo=new ImageView(this);logo.setImageResource(R.drawable.mascot);logo.setScaleType(ImageView.ScaleType.FIT_CENTER);header.addView(logo,new LinearLayout.LayoutParams(dp(54),dp(54)));
        TextView h=text(label,22,WHITE,true);h.setPadding(dp(10),0,0,0);header.addView(h,new LinearLayout.LayoutParams(0,-2,1));add(root,header);
        ScrollView sv=new ScrollView(this);sv.setFillViewport(true);body=column();body.setPadding(dp(16),dp(16),dp(16),dp(24));sv.addView(body);root.addView(sv,new LinearLayout.LayoutParams(-1,0,1));
    }
    void home(){
        editMode=false;getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);screen("Carbolova kuchařka",false);
        TextView intro=text("Moje rodinné recepty",24,INK,true);add(body,intro);gap(body,6);
        add(body,text(recipes.length()+" uložených receptů",15,MUTED,false));gap(body,16);
        button(body,"＋ Přidat recept",GREEN,()->edit(new JSONObject()));
        button(body,"Vyfotit nebo načíst recept",BROWN,()->{edit(new JSONObject());chooseImage(true);});
        EditText search=new EditText(this);search.setSingleLine(true);search.setTextSize(17);search.setTextColor(INK);search.setHintTextColor(MUTED);search.setHint("Hledat název nebo surovinu");search.setPadding(dp(12),dp(10),dp(12),dp(10));search.setBackground(bg(WHITE,9));search.setText(query);add(body,search);gap(body,10);
        LinearLayout controls=row();small(controls,filter.isEmpty()?"Všechny kategorie":filter,()->categoryFilter());small(controls,favoriteOnly?"♥ Oblíbené":"♡ Oblíbené",()->{favoriteOnly=!favoriteOnly;home();});add(body,controls);
        LinearLayout more=row();small(more,"Co dnes uvařit?",this::randomRecipe);small(more,"Nastavení",this::settings);add(body,more);gap(body,14);
        list=column();add(body,list);
        search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int a,int b,int c){query=s.toString();renderList();}public void afterTextChanged(Editable e){}});
        renderList();
    }
    String normalized(String s){return Normalizer.normalize(s,Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT);}
    ArrayList<JSONObject> matching(){ArrayList<JSONObject> r=new ArrayList<>();String q=normalized(query);for(int i=0;i<recipes.length();i++){JSONObject x=recipes.optJSONObject(i);if(x==null)continue;if(favoriteOnly&&!x.optBoolean("fav"))continue;if(!filter.isEmpty()&&!filter.equals(x.optString("category")))continue;if(!normalized(x.optString("title")+" "+x.optString("ingredients")).contains(q))continue;r.add(x);}return r;}
    void renderList(){list.removeAllViews();ArrayList<JSONObject> found=matching();if(found.isEmpty())add(list,text("Žádné recepty k zobrazení. Přidejte recept nebo změňte filtr.",17,INK,false));
        for(JSONObject x:found){LinearLayout card=row();card.setPadding(dp(12),dp(14),dp(12),dp(14));card.setBackground(bg(WHITE,12));String photo=x.optString("food");ImageView iv=new ImageView(this);iv.setScaleType(ImageView.ScaleType.CENTER_CROP);Bitmap bmp=bitmap(photo);if(bmp!=null)iv.setImageBitmap(bmp);else{iv.setImageResource(R.drawable.mascot);iv.setScaleType(ImageView.ScaleType.FIT_CENTER);}card.addView(iv,new LinearLayout.LayoutParams(dp(66),dp(66)));LinearLayout labels=column();labels.setPadding(dp(12),0,0,0);add(labels,text(x.optString("title")+(x.optBoolean("fav")?"  ♥":""),20,INK,true));add(labels,text(x.optString("category","Ostatní")+" · "+x.optString("minutes","—")+" min",15,MUTED,false));card.addView(labels,new LinearLayout.LayoutParams(0,-2,1));card.setOnClickListener(v->detail(x));add(list,card);gap(list,9);}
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
    EditText field(String label,String value,boolean multi){add(body,text(label,16,GREEN,true));EditText e=new EditText(this);e.setTextSize(18);e.setTextColor(INK);e.setText(value);e.setBackground(bg(WHITE,8));e.setPadding(dp(12),dp(12),dp(12),dp(12));e.setInputType(multi?android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES:android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);e.setMinLines(multi?4:1);e.setGravity(Gravity.TOP|Gravity.START);add(body,e);gap(body,12);return e;}
    ImageView preview(String s){ImageView v=new ImageView(this);v.setScaleType(ImageView.ScaleType.FIT_CENTER);Bitmap b=bitmap(s);v.setImageBitmap(b);if(b==null)v.setVisibility(View.GONE);add(body,v);v.getLayoutParams().height=dp(200);return v;}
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
        steps=field("Postup přípravy",x.optString("steps"),true);
        notes=field("Poznámky a tipy",x.optString("notes"),true);
        source=field("Autor / zdroj",x.optString("source"),false);
        button(body,"Fotografie originálního receptu / OCR",BROWN,()->chooseImage(true));originalView=preview(original);
        if(!original.isEmpty())button(body,"Znovu rozpoznat text",GREEN,()->{Bitmap b=bitmap(original);if(b!=null)recognize(InputImage.fromBitmap(b,0));});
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
                TextView v=(TextView)super.getView(position,convertView,parent);v.setTextColor(INK);v.setTextSize(18);v.setPadding(dp(12),dp(14),dp(8),dp(14));return v;
            }
            @Override public View getDropDownView(int position,View convertView,android.view.ViewGroup parent){
                TextView v=(TextView)super.getDropDownView(position,convertView,parent);v.setTextColor(position==values.size()-1?GREEN:INK);v.setTextSize(18);v.setMinHeight(dp(52));v.setPadding(dp(16),dp(12),dp(12),dp(12));return v;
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
    JSONObject draft(){JSONObject d=new JSONObject();try{d.put("id",editingId);d.put("title",title.getText().toString().trim());d.put("category",selectedCategory);d.put("portions",portions.getText().toString());d.put("minutes",minutes.getText().toString());d.put("ingredients",ingredients.getText().toString());d.put("steps",steps.getText().toString());d.put("notes",notes.getText().toString());d.put("source",source.getText().toString());d.put("original",original);d.put("food",food);d.put("fav",base.optBoolean("fav"));}catch(Exception e){}return d;}
    void saveDraft(){JSONObject d=draft();if(d.optString("title").isEmpty()){title.setError("Zadejte název receptu");title.requestFocus();return;}try{if(editingId.isEmpty())d.put("id",UUID.randomUUID().toString());if(d.optString("category").isEmpty())d.put("category","Ostatní");JSONArray next=new JSONArray();boolean replaced=false;for(int i=0;i<recipes.length();i++){JSONObject r=recipes.optJSONObject(i);if(r!=null&&r.optString("id").equals(d.optString("id"))){next.put(d);replaced=true;}else next.put(r);}if(!replaced)next.put(d);if(save(next)){toast("Recept uložen");detail(d);}}catch(Exception e){toast("Uložení se nezdařilo.");}}
    void chooseImage(boolean o){captureOriginal=o;new AlertDialog.Builder(this).setTitle(o?"Originál receptu":"Fotografie jídla").setItems(new String[]{"Vyfotit","Vybrat z galerie"},(d,i)->{if(i==1){Intent in=new Intent(Intent.ACTION_OPEN_DOCUMENT);in.setType("image/*");in.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(in,PHOTO);}else try{File dir=new File(getCacheDir(),"camera");dir.mkdirs();cameraFile=File.createTempFile("photo",".jpg",dir);Uri u=FileProvider.getUriForFile(this,getPackageName()+".files",cameraFile);Intent in=new Intent(MediaStore.ACTION_IMAGE_CAPTURE);in.putExtra(MediaStore.EXTRA_OUTPUT,u);in.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);in.setClipData(ClipData.newRawUri("Fotografie",u));startActivityForResult(in,CAMERA);}catch(Exception e){toast("Fotoaparát není dostupný.");}}).show();}
    void receiveImage(Uri uri){try{ImageDecoder.Source s=ImageDecoder.createSource(getContentResolver(),uri);Bitmap b=ImageDecoder.decodeBitmap(s,(decoder,info,src)->{int max=Math.max(info.getSize().getWidth(),info.getSize().getHeight());if(max>2400)decoder.setTargetSampleSize(Math.max(1,(int)Math.ceil(max/2400.0)));decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);});ByteArrayOutputStream o=new ByteArrayOutputStream();b.compress(Bitmap.CompressFormat.JPEG,90,o);String encoded=android.util.Base64.encodeToString(o.toByteArray(),android.util.Base64.NO_WRAP);if(captureOriginal){original=encoded;originalView.setImageBitmap(b);originalView.setVisibility(View.VISIBLE);new AlertDialog.Builder(this).setTitle("Rozpoznat recept?").setMessage("Text bude rozpoznán v telefonu. Výsledek můžete před uložením upravit.").setPositiveButton("Rozpoznat",(d,w)->recognize(InputImage.fromBitmap(b,0))).setNegativeButton("Jen uložit fotografii",null).show();}else{food=encoded;foodView.setImageBitmap(b);foodView.setVisibility(View.VISIBLE);}}catch(Exception e){toast("Fotografii se nepodařilo načíst.");}}
    void recognize(InputImage in){toast("Rozpoznávám text…");com.google.mlkit.vision.text.TextRecognizer recognizer=TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS);recognizer.process(in).addOnSuccessListener(result->{recognizer.close();if(!editMode)return;String raw=result.getText().trim();if(raw.isEmpty()){toast("Žádný čitelný text. Zkuste ostřejší fotografii.");return;}String[] parsed=parse(raw);LinearLayout l=column();l.setPadding(dp(14),dp(8),dp(14),0);EditText all=new EditText(this);all.setText(raw);all.setMinLines(5);add(l,all);new AlertDialog.Builder(this).setTitle("Rozpoznaný text – zkontrolujte").setView(l).setPositiveButton("Rozdělit do polí",(d,w)->{String[] p=parse(all.getText().toString());if(title.getText().toString().trim().isEmpty())title.setText(p[0]);append(ingredients,p[1]);append(steps,p[2]);toast("Zkontrolujte ingredience a postup.");}).setNeutralButton("Vložit celý do postupu",(d,w)->append(steps,all.getText().toString())).setNegativeButton("Zrušit",null).show();}).addOnFailureListener(e->{recognizer.close();toast("Rozpoznání se nezdařilo. Originál zůstává uložen.");});}
    void append(EditText e,String s){if(!s.isEmpty())e.append((e.length()>0?"\n":"")+s);}
    static String[] parse(String raw){String[] lines=raw.split("\\r?\\n");String name="",ing="",step="";int mode=0;for(String line:lines){String l=line.trim();if(l.isEmpty())continue;String n=Normalizer.normalize(l,Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT);if(n.matches("^(ingredience|prisady|suroviny|potrebujeme|co budeme potrebovat)[: ]*$")){mode=1;continue;}if(n.matches("^(postup|priprava|postup pripravy|jak na to)[: ]*$")){mode=2;continue;}if(name.isEmpty()&&mode==0){name=l;continue;}if(mode==0){if(n.matches("^(\\d|[¼½¾]|[-•]).*")||n.matches(".*( g | kg | ml | lzice| lzicka| ks).*"))mode=1;else mode=2;}if(mode==1)ing+=(ing.isEmpty()?"":"\n")+l;else step+=(step.isEmpty()?"":"\n")+l;}return new String[]{name,ing,step};}
    void detail(JSONObject x){editMode=false;screen(x.optString("title"),true);if(!x.optString("food").isEmpty())preview(x.optString("food"));add(body,text(x.optString("category")+"   ·   "+x.optString("portions","—")+" porcí   ·   "+x.optString("minutes","—")+" min",16,GREEN,true));gap(body,12);
        LinearLayout rr=row();small(rr,x.optBoolean("fav")?"♥ Oblíbené":"♡ Oblíbit",()->{try{x.put("fav",!x.optBoolean("fav"));save(recipes);detail(x);}catch(Exception e){}});small(rr,"Upravit",()->edit(x));add(body,rr);gap(body,14);
        section("Ingredience",x.optString("ingredients"));section("Postup přípravy",x.optString("steps"));section("Poznámky",x.optString("notes"));section("Autor / zdroj",x.optString("source"));
        if(!x.optString("original").isEmpty())button(body,"Zobrazit originál receptu",BROWN,()->{screen("Originál receptu",true);ImageView iv=preview(x.optString("original"));iv.getLayoutParams().height=dp(650);button(body,"Zpět na recept",GREEN,()->detail(x));});
        button(body,"Režim vaření",GREEN,()->cook(x));button(body,"Export do PDF",BROWN,()->{ArrayList<JSONObject> a=new ArrayList<>();a.add(x);exportPdf(a);});
        button(body,"Odstranit recept",0xff9a4536,()->new AlertDialog.Builder(this).setTitle("Odstranit recept?").setMessage(x.optString("title")).setPositiveButton("Odstranit",(d,w)->{JSONArray a=new JSONArray();for(int i=0;i<recipes.length();i++){JSONObject r=recipes.optJSONObject(i);if(r!=null&&!r.optString("id").equals(x.optString("id")))a.put(r);}if(save(a))home();}).setNegativeButton("Zrušit",null).show());
    }
    void section(String heading,String value){if(value.isEmpty())return;add(body,text(heading,21,GREEN,true));gap(body,6);add(body,text(value,19,INK,false));gap(body,16);}
    void cook(JSONObject x){screen("Režim vaření",true);getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);add(body,text(x.optString("title"),26,INK,true));gap(body,12);add(body,text("Ingredience",22,GREEN,true));for(String s:x.optString("ingredients").split("\\n")){if(s.trim().isEmpty())continue;CheckBox c=new CheckBox(this);c.setText(s);c.setTextSize(21);add(body,c);}gap(body,12);add(body,text("Postup",22,GREEN,true));add(body,text(x.optString("steps"),23,INK,false));gap(body,14);TextView countdown=text("Minutka",24,GREEN,true);add(body,countdown);button(body,"Nastavit minutku",BROWN,()->{EditText e=new EditText(this);e.setInputType(2);e.setHint("Počet minut");new AlertDialog.Builder(this).setTitle("Kuchyňská minutka").setView(e).setPositiveButton("Spustit",(d,w)->{try{long m=Long.parseLong(e.getText().toString());if(m<1||m>1440)throw new Exception();if(timer!=null)timer.cancel();timer=new CountDownTimer(m*60000,1000){public void onTick(long ms){countdown.setText(String.format(Locale.ROOT,"%d:%02d",ms/60000,(ms/1000)%60));}public void onFinish(){countdown.setText("Hotovo!");new AlertDialog.Builder(MainActivity.this).setTitle("Minutka vypršela").setPositiveButton("OK",null).show();}}.start();}catch(Exception ex){toast("Zadejte platný počet minut.");}}).setNegativeButton("Zrušit",null).show();});button(body,"Ukončit vaření",GREEN,()->{getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);detail(x);});}
    void settings(){editMode=false;screen("Nastavení",true);paletteSettings();section("Zálohování","Záloha zahrnuje recepty i fotografie. Uložte ji mimo telefon pro případ ztráty zařízení.");button(body,"Vytvořit ZIP zálohu",GREEN,()->createDoc(BACKUP,"application/zip","Carbolova-kucharka-zaloha.zip"));button(body,"Obnovit ze ZIP zálohy",BROWN,()->{Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,RESTORE);});button(body,"Export celé kuchařky do PDF",GREEN,()->{ArrayList<JSONObject>a=new ArrayList<>();for(int i=0;i<recipes.length();i++)a.add(recipes.optJSONObject(i));exportPdf(a);});section("Aktualizace","Verze "+version());button(body,"Zkontrolovat aktualizace",GREEN,()->checkUpdate(true));button(body,"GitHub – vydané verze",BROWN,()->open(REPO+"/releases"));add(body,text("Carbolova kuchařka · Vánoce 2026",15,GREEN,true));}
    void createDoc(int code,String mime,String name){Intent i=new Intent(Intent.ACTION_CREATE_DOCUMENT);i.setType(mime);i.addCategory(Intent.CATEGORY_OPENABLE);i.putExtra(Intent.EXTRA_TITLE,name);startActivityForResult(i,code);}
    static String read(InputStream is,int max)throws IOException{ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] buf=new byte[8192];int n;while((n=is.read(buf))!=-1){if(out.size()+n>max)throw new IOException("Too large");out.write(buf,0,n);}return out.toString("UTF-8");}
    @Override protected void onActivityResult(int request,int result,Intent data){super.onActivityResult(request,result,data);if(result!=RESULT_OK)return;Uri u=data==null?null:data.getData();try{if(request==PHOTO&&u!=null&&editMode)receiveImage(u);else if(request==CAMERA&&cameraFile!=null&&editMode)receiveImage(Uri.fromFile(cameraFile));else if(request==BACKUP&&u!=null){try(ZipOutputStream z=new ZipOutputStream(getContentResolver().openOutputStream(u))){z.putNextEntry(new ZipEntry("recipes.json"));z.write(recipes.toString().getBytes(StandardCharsets.UTF_8));z.closeEntry();}toast("Záloha vytvořena.");}else if(request==RESTORE&&u!=null){JSONArray dataSet=null;try(ZipInputStream z=new ZipInputStream(getContentResolver().openInputStream(u))){ZipEntry entry;while((entry=z.getNextEntry())!=null){if(entry.getName().equals("recipes.json")){dataSet=new JSONArray(read(z,80*1024*1024));break;}}}if(dataSet==null)throw new IOException();for(int j=0;j<dataSet.length();j++){JSONObject r=dataSet.optJSONObject(j);if(r==null||r.optString("id").isEmpty()||r.optString("title").isEmpty())throw new IOException();}final JSONArray restored=dataSet;new AlertDialog.Builder(this).setTitle("Obnovit "+restored.length()+" receptů?").setMessage("Stávající recepty budou nahrazeny obsahem zálohy.").setPositiveButton("Nahradit",(d,w)->{if(save(restored)){toast("Obnoveno.");home();}}).setNegativeButton("Zrušit",null).show();}else if(request==PDF&&u!=null&&pdfItems!=null){try(OutputStream out=getContentResolver().openOutputStream(u)){writePdf(out,pdfItems);}toast("PDF uloženo.");}}
        catch(Exception e){toast("Operace se nezdařila. Zkontrolujte soubor a místo v úložišti.");}}
    void exportPdf(ArrayList<JSONObject> a){if(a.isEmpty()){toast("Nejsou žádné recepty.");return;}pdfItems=a;createDoc(PDF,"application/pdf",a.size()==1?a.get(0).optString("title").replaceAll("[/\\\\:*?\"<>|]","-")+".pdf":"Carbolova-kucharka.pdf");}
    void writePdf(OutputStream out,ArrayList<JSONObject> items)throws IOException{PdfDocument doc=new PdfDocument();try{int page=0;Bitmap logo=BitmapFactory.decodeResource(getResources(),R.drawable.mascot);for(JSONObject x:items){
        String content=x.optString("title")+"\n"+x.optString("category")+"  •  "+x.optString("portions")+" porcí  •  "+x.optString("minutes")+" min\n\nINGREDIENCE\n"+x.optString("ingredients")+"\n\nPOSTUP PŘÍPRAVY\n"+x.optString("steps")+(x.optString("notes").isEmpty()?"":"\n\nPOZNÁMKY\n"+x.optString("notes"))+(x.optString("source").isEmpty()?"":"\n\nZDROJ\n"+x.optString("source"));
        TextPaint p=new TextPaint(Paint.ANTI_ALIAS_FLAG);p.setColor(INK);p.setTextSize(14);StaticLayout layout=StaticLayout.Builder.obtain(content,0,content.length(),p,495).setLineSpacing(3,1).build();int offset=0;
        while(offset<layout.getHeight()){page++;PdfDocument.Page pg=doc.startPage(new PdfDocument.PageInfo.Builder(595,842,page).create());Canvas c=pg.getCanvas();Paint a=new Paint(Paint.ANTI_ALIAS_FLAG);a.setColor(GREEN);a.setTextSize(20);a.setTypeface(Typeface.DEFAULT_BOLD);c.drawBitmap(logo,null,new Rect(48,24,90,66),a);c.drawText("Carbolova kuchařka",104,50,a);a.setStrokeWidth(1);c.drawLine(48,75,547,75,a);a.setTextSize(10);c.drawText("Carbolova kuchařka",48,818,a);c.drawText(String.valueOf(page),530,818,a);
        int startLine=layout.getLineForVertical(offset),endLine=startLine;while(endLine<layout.getLineCount()&&layout.getLineBottom(endLine)-offset<=708)endLine++;int next=endLine==startLine?layout.getLineBottom(startLine):layout.getLineBottom(endLine-1);
        c.save();c.clipRect(48,90,547,90+next-offset);c.translate(48,90-offset);layout.draw(c);c.restore();doc.finishPage(pg);offset=next;}
    }doc.writeTo(out);}finally{doc.close();}}
    String version(){try{return getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(Exception e){return "1.0.1";}}
    int compare(String a,String b){String[] aa=a.replaceFirst("^v","").split("\\."),bb=b.replaceFirst("^v","").split("\\.");for(int i=0;i<Math.max(aa.length,bb.length);i++){int x=i<aa.length?Integer.parseInt(aa[i]):0,y=i<bb.length?Integer.parseInt(bb[i]):0;if(x!=y)return Integer.compare(x,y);}return 0;}
    void checkUpdate(boolean explicit){if(updateChecking)return;updateChecking=true;new Thread(()->{try{HttpURLConnection conn=(HttpURLConnection)new URL(API).openConnection();conn.setConnectTimeout(6000);conn.setReadTimeout(6000);conn.setRequestProperty("Accept","application/vnd.github+json");JSONObject data;try(InputStream in=conn.getInputStream()){data=new JSONObject(read(in,1024*1024));}finally{conn.disconnect();}String tag=data.optString("tag_name");String link="";JSONArray assets=data.optJSONArray("assets");if(assets!=null)for(int i=0;i<assets.length();i++){JSONObject a=assets.optJSONObject(i);if(a!=null&&a.optString("name").equals("Carbolova-kucharka.apk"))link=a.optString("browser_download_url");}final String download=link;boolean newer=compare(tag,version())>0;runOnUiThread(()->{updateChecking=false;if(isFinishing())return;if(newer&&download.startsWith(REPO+"/releases/download/"))new AlertDialog.Builder(this).setTitle("Nová verze "+tag).setMessage("Je dostupná aktualizace. Stažené APK nainstalujte jako aktualizaci. Vaše recepty zůstanou v aplikaci.").setPositiveButton("Stáhnout APK",(d,w)->open(download)).setNegativeButton("Později",null).show();else if(explicit)toast(newer?"Nová verze zatím nemá APK.":"Máte aktuální verzi.");});}catch(Exception e){runOnUiThread(()->{updateChecking=false;if(explicit)toast("Aktualizaci se nepodařilo ověřit.");});}}).start();}
    void open(String url){try{startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(url)));}catch(Exception e){toast("Odkaz se nepodařilo otevřít.");}}
    void confirmLeave(){new AlertDialog.Builder(this).setTitle("Opustit úpravy?").setMessage("Neuložené změny budou ztraceny.").setPositiveButton("Opustit",(d,w)->home()).setNegativeButton("Pokračovat",null).show();}
    @Override public void onBackPressed(){if(editMode)confirmLeave();else home();}
}
