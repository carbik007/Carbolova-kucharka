package cz.carbol.kucharka;
import org.junit.Test;
import static org.junit.Assert.*;
public class PantryMatchTest {
    @Test public void matchesCommonCzechForms(){
        PantryMatch.Result r=PantryMatch.compare("500 g brambor\n2 vejce\n100 g mouky\n1 l mléka","brambory, vajíčka, mouka");
        assertEquals(3,r.have.size());assertEquals(1,r.missing.size());
    }
    @Test public void requiresAllWords(){assertFalse(PantryMatch.matches("hovězí maso","kuřecí maso"));assertTrue(PantryMatch.matches("200 g kuřecího masa","kuřecí maso"));}
    @Test public void skipsEmptyInventory(){assertEquals(0,PantryMatch.compare("sůl\n2 vejce"," , ").have.size());}
}
