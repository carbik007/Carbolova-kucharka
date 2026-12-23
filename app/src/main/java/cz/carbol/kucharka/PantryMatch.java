package cz.carbol.kucharka;
import java.text.Normalizer;
import java.util.*;

final class PantryMatch {
    private static final Set<String> IGNORED=new HashSet<>(Arrays.asList("g","kg","dkg","mg","ml","cl","dl","l","ks","kus","kusy","kusu","lzice","lzicky","lzicka","hrnek","hrnku","spetka","podle","chuti","na","a","nebo","cerstve","cerstvy","cerstva","mlete","mlety","mleta"));
    static List<String> words(String s){
        String norm=Normalizer.normalize(s,Normalizer.Form.NFD).replaceAll("\\p{M}","").toLowerCase(Locale.ROOT);
        ArrayList<String> out=new ArrayList<>();
        for(String w:norm.split("[^a-z]+"))if(!w.isEmpty()&&!IGNORED.contains(w)){if(w.matches("vejce|vajec|vajick.*"))w="vejce";if(w.matches("sul|soli"))w="sul";out.add(w);}
        return out;
    }
    static boolean similar(String a,String b){
        if(a.equals(b))return true;
        int n=Math.min(a.length(),b.length());int k=0;while(k<n&&a.charAt(k)==b.charAt(k))k++;
        return (k>=4&&a.length()-k<=2&&b.length()-k<=2)||(k==3&&a.length()==4&&b.length()==4);
    }
    static boolean matches(String ingredient,String pantry){
        List<String> line=words(ingredient),input=words(pantry);if(input.isEmpty()||line.isEmpty())return false;
        for(String a:input){boolean found=false;for(String b:line)if(similar(a,b)){found=true;break;}if(!found)return false;}
        return true;
    }
    static class Result{
        final List<String> have=new ArrayList<>(),missing=new ArrayList<>();
        int count(){return have.size()+missing.size();}
        double ratio(){return count()==0?0:(double)have.size()/count();}
    }
    static Result compare(String ingredients,String inventory){
        Result r=new Result();String[] items=inventory.split("[\\n,;]+");
        for(String line:ingredients.split("\\r?\\n")){
            line=line.trim();if(line.isEmpty())continue;boolean match=false;
            for(String item:items)if(matches(line,item)){match=true;break;}
            (match?r.have:r.missing).add(line);
        }return r;
    }
}
