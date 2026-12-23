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

    @Test public void convertsCategorizedUnits(){
        assertEquals(0.45359237,RecipeTools.convertCategory(1,0,5,3),0.0000001);
        assertEquals(15,RecipeTools.convertCategory(1,1,5,0),0.000001);
        assertEquals(250,RecipeTools.convertCategory(1,1,6,0),0.000001);
        assertEquals(356,RecipeTools.convertCategory(180,2,0,1),0.000001);
        assertEquals(-40,RecipeTools.convertCategory(-40,2,1,0),0.000001);
        assertEquals(273.15,RecipeTools.convertCategory(0,2,0,2),0.000001);
        assertEquals(90,RecipeTools.convertCategory(1.5,3,2,1),0.000001);
        assertEquals(2.54,RecipeTools.convertCategory(1,4,3,1),0.000001);
        assertEquals("0,000001",RecipeTools.formatConversion(RecipeTools.convertCategory(1,0,0,3)));
    }
    @Test(expected=IllegalArgumentException.class) public void rejectsImpossibleTemperature(){RecipeTools.convertCategory(-300,2,0,1);}
    @Test(expected=IllegalArgumentException.class) public void rejectsNegativeMass(){RecipeTools.convertCategory(-1,0,0,1);}
}
