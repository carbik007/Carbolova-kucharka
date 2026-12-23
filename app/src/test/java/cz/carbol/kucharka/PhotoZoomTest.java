package cz.carbol.kucharka;
import org.junit.Test;
import static org.junit.Assert.*;
public class PhotoZoomTest {
    @Test public void fitsAndResets(){
        PhotoZoom t=new PhotoZoom();t.size(400,600,1000,2000);
        assertEquals(.3f,t.fit,.001f);
        t.scale(3,200,300);t.move(999,999);
        assertEquals(250,t.x,.001f);assertEquals(600,t.y,.001f);
        t.reset();assertEquals(1,t.zoom,.001f);assertEquals(0,t.x,.001f);
    }
    @Test public void anchorAndLimit(){
        PhotoZoom t=new PhotoZoom();t.size(400,400,400,400);
        t.scale(2,300,250);assertEquals(-100,t.x,.001f);assertEquals(-50,t.y,.001f);
        t.scale(20,200,200);assertEquals(6,t.zoom,.001f);
        t.scale(.5f,200,200);assertEquals(1,t.zoom,.001f);assertEquals(0,t.y,.001f);
    }
}
