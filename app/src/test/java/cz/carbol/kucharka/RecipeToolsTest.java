package cz.carbol.kucharka;
import org.junit.Test;
import static org.junit.Assert.*;
public class RecipeToolsTest {
    @Test public void scalesCommonAmounts(){
        assertEquals("400 g mouky\n1 l vody\n2–4 vejce\nsůl dle chuti",RecipeTools.scale("200 g mouky\n½ l vody\n1–2 vejce\nsůl dle chuti",2));
        assertEquals("3,5 l mléka",RecipeTools.scale("1 3/4 l mléka",2));
        assertEquals("250 g masa",RecipeTools.scale("500 g masa",0.5));
    }
    @Test public void convertsCompatibleUnits(){
        assertEquals(250,RecipeTools.convert(.25,2,0),0.00001);
        assertEquals(75,RecipeTools.convert(7.5,1,0),0.00001);
        assertEquals(2.5,RecipeTools.convert(250,3,4),0.00001);
    }
    @Test(expected=IllegalArgumentException.class) public void rejectsMassToVolume(){RecipeTools.convert(1,2,5);}
}
