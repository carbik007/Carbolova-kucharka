package cz.carbol.kucharka;
import org.junit.Test;
import static org.junit.Assert.*;
import java.net.URLDecoder;
public class ApetitSearchTest {
    @Test public void restrictsAndEncodes() throws Exception {
        String url=ApetitSearch.url(" brambory, kuřecí maso\nvejce ");
        assertEquals("https://www.google.com/search?q=site:apetitonline.cz/recept brambory kuřecí maso vejce",URLDecoder.decode(url,"UTF-8"));
        assertEquals("brambory",ApetitSearch.first(" , brambory, vejce"));
    }
}
