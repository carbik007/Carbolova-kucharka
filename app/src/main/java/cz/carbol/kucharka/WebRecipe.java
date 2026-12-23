package cz.carbol.kucharka;

import org.json.*;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.regex.*;

public final class WebRecipe {
    private WebRecipe(){}
    public static JSONObject fetch(String address)throws Exception{
        URI uri=new URI(address.trim());
        if(!"https".equalsIgnoreCase(uri.getScheme())||uri.getHost()==null||uri.getUserInfo()!=null)throw new IllegalArgumentException("Použijte úplný odkaz HTTPS.");
        Document doc=Jsoup.connect(uri.toString()).userAgent("CarbolovaKucharka/1.0.2").timeout(15000).maxBodySize(5*1024*1024).get();
        for(Element script:doc.select("script[type=application/ld+json]")){
            try{
                Object data=new JSONTokener(script.data().trim()).nextValue();
                JSONObject recipe=findRecipe(data,0);
                if(recipe!=null){
                    JSONObject result=convert(recipe,address);
                    if(!result.optString("title").isEmpty())return result;
                }
            }catch(JSONException ignored){}
        }
        // Microdata sites without JSON-LD.
        Element r=doc.selectFirst("[itemtype$=/Recipe]");
        if(r!=null){
            JSONObject result=new JSONObject();
            result.put("title",property(r,"name"));
            ArrayList<String> ingredients=new ArrayList<>(),steps=new ArrayList<>();
            for(Element e:r.select("[itemprop=recipeIngredient], [itemprop=ingredients]"))ingredients.add(e.text());
            for(Element e:r.select("[itemprop=recipeInstructions]"))steps.add(e.text());
            result.put("ingredients",String.join("\n",ingredients));result.put("steps",String.join("\n",steps));
            result.put("source",address);result.put("portions",portionNumber(property(r,"recipeYield")));result.put("minutes",minutes(property(r,"totalTime")));
            if(!result.optString("title").isEmpty()&&(!ingredients.isEmpty()||!steps.isEmpty()))return result;
        }
        throw new IllegalStateException("Na stránce nebyl nalezen strojově čitelný recept.");
    }
    static String property(Element e,String name){Element x=e.selectFirst("[itemprop="+name+"]");if(x==null)return "";return x.hasAttr("content")?x.attr("content"):x.text();}
    static JSONObject findRecipe(Object o,int depth){
        if(depth>32)return null;
        if(o instanceof JSONObject){JSONObject x=(JSONObject)o;Object type=x.opt("@type");
            if(type instanceof String&&"Recipe".equalsIgnoreCase(((String)type).replaceFirst("^.*/","")))return x;
            if(type instanceof JSONArray){JSONArray a=(JSONArray)type;for(int i=0;i<a.length();i++)if("Recipe".equalsIgnoreCase(a.optString(i).replaceFirst("^.*/","")))return x;}
            java.util.Iterator<String> keys=x.keys();while(keys.hasNext()){JSONObject match=findRecipe(x.opt(keys.next()),depth+1);if(match!=null)return match;}
        }else if(o instanceof JSONArray){JSONArray a=(JSONArray)o;for(int i=0;i<a.length();i++){JSONObject match=findRecipe(a.opt(i),depth+1);if(match!=null)return match;}}
        return null;
    }
    static String plain(Object value){if(value==null||value==JSONObject.NULL)return "";return Jsoup.parse(String.valueOf(value)).text();}
    static String first(Object o){if(o instanceof JSONArray)return first(((JSONArray)o).opt(0));return plain(o);}
    static String lines(Object o){ArrayList<String> a=new ArrayList<>();collect(o,a,0);return String.join("\n",a);}
    static void collect(Object o,ArrayList<String> out,int depth){if(depth>32||o==null||o==JSONObject.NULL)return;
        if(o instanceof JSONArray){JSONArray a=(JSONArray)o;for(int i=0;i<a.length();i++)collect(a.opt(i),out,depth+1);}
        else if(o instanceof JSONObject){JSONObject j=(JSONObject)o;if(j.has("itemListElement")){String name=plain(j.opt("name"));if(!name.isEmpty())out.add(name);collect(j.opt("itemListElement"),out,depth+1);}else if(j.has("text"))collect(j.opt("text"),out,depth+1);else if(j.has("name"))collect(j.opt("name"),out,depth+1);}
        else{String s=plain(o);if(!s.isEmpty())out.add(s);}
    }
    static String portionNumber(String raw){Matcher m=Pattern.compile("\\d+").matcher(raw);return m.find()?m.group():"";}
    static String minutes(String raw){try{long n=Duration.parse(raw).toMinutes();return n>0?Long.toString(n):"";}catch(Exception e){return "";}}
    static JSONObject convert(JSONObject j,String address)throws JSONException{
        JSONObject out=new JSONObject();out.put("title",first(j.opt("name")));
        out.put("ingredients",lines(j.opt("recipeIngredient")));out.put("steps",lines(j.opt("recipeInstructions")));
        out.put("portions",portionNumber(first(j.opt("recipeYield"))));String duration=minutes(first(j.opt("totalTime")));
        if(duration.isEmpty()){String p=minutes(first(j.opt("prepTime"))),c=minutes(first(j.opt("cookTime")));if(!p.isEmpty()||!c.isEmpty())duration=Long.toString((p.isEmpty()?0:Long.parseLong(p))+(c.isEmpty()?0:Long.parseLong(c)));}
        out.put("minutes",duration);out.put("source",address);out.put("notes",first(j.opt("description")));return out;
    }
}
