import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.fonts.Font;
import android.graphics.fonts.FontFamily;
import android.graphics.fonts.FontStyle;
import android.graphics.text.PositionedGlyphs;
import android.graphics.text.TextRunShaper;
import android.os.Build;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.GraphicsMode;
import static org.junit.Assert.assertTrue;

/** Temporary acceptance probe, not application code. Uses native Skia/Minikin via Robolectric. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk = 35, manifest = Config.NONE)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class NativeFontProbeTest {
    private static final float SIZE = 32f;
    private static final String[] RUNS = {
        "MMMMMMMMMMMMMMMMMMMM", "iiiiiiiiiiiiiiiiiiii", "01234567890123456789",
        "== != -> => <= >= && ||", "ManagedActionBase", "1 & item & -20.0 & 1/2 & 3/2",
        "ABCDEFGHIJKLMNOPQRSTUVWXYZ", "abcdefghijklmnopqrstuvwxyz", "!\"#$%&'()*+,-./:;<=>?@[\\]^_`{|}~"
    };
    private static final String[] CJK = {"中", "国", "文", "测", "试", "，", "。", "（", "）"};
    private static final String[] ROWS = {
        "|01234567890123456789|", "|中中中中中中中中中中|", "|中文测试中文测试中文|",
        "|AB中文CD中文EF中文GH|", "== != -> => <= >= && ||",
        "┌──────────────────┐", "│中文测试ABCD中文  │", "│中文测试ABCD中文  │", "└──────────────────┘",
        "█▀▄▌▐░▒▓  😀  é", "（标点），。！？"
    };

    private static class Family {
        final String name; final Typeface typeface;
        Family(String name, Typeface typeface) { this.name = name; this.typeface = typeface; }
    }

    private static Font face(File root, String path, int weight, boolean italic) throws Exception {
        File file = new File(root, path);
        assertTrue("Font file exists: " + file, file.isFile());
        return new Font.Builder(file).setWeight(weight)
            .setSlant(italic ? FontStyle.FONT_SLANT_ITALIC : FontStyle.FONT_SLANT_UPRIGHT).build();
    }

    private static Typeface family(Font... faces) {
        FontFamily.Builder b = new FontFamily.Builder(faces[0]);
        for (int n = 1; n < faces.length; n++) b.addFont(faces[n]);
        return new Typeface.CustomFallbackBuilder(b.build()).setSystemFallback("sans-serif").build();
    }

    private static Paint paint(Typeface typeface, int style) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setSubpixelText(true);
        p.setTypeface(style == Typeface.NORMAL ? typeface : Typeface.create(typeface, style));
        p.setTextSize(SIZE);
        p.setColor(Color.WHITE);
        return p;
    }

    @Test public void measureAndRenderRealFonts() throws Exception {
        File root = new File(System.getProperty("probe.fontRoot"));
        File out = new File(System.getProperty("probe.output"));
        assertTrue(out.isDirectory() || out.mkdirs());
        List<Family> families = new ArrayList<>();
        families.add(new Family("JetBrains Mono + Android fallback", family(
            face(root,"JetBrainsMono-Regular.ttf",400,false),
            face(root,"JetBrainsMono-Bold.ttf",700,false),
            face(root,"JetBrainsMono-Italic.ttf",400,true),
            face(root,"JetBrainsMono-BoldItalic.ttf",700,true))));
        families.add(new Family("LXGW Bright Code GB", family(
            face(root,"lxgw/LXGWBrightCodeGB-Regular.ttf",400,false),
            face(root,"lxgw/LXGWBrightCodeGB-Italic.ttf",400,true))));
        if (new File(root,"sarasa/SarasaFixedSC-Regular.ttf").isFile()) families.add(new Family("Sarasa Fixed SC", family(
            face(root,"sarasa/SarasaFixedSC-Regular.ttf",400,false),
            face(root,"sarasa/SarasaFixedSC-Bold.ttf",700,false),
            face(root,"sarasa/SarasaFixedSC-Italic.ttf",400,true),
            face(root,"sarasa/SarasaFixedSC-BoldItalic.ttf",700,true))));
        if (new File(root,"NotoSansMonoCJKsc-Regular.otf").isFile()) families.add(new Family("Noto Sans Mono CJK SC", family(
            face(root,"NotoSansMonoCJKsc-Regular.otf",400,false),
            face(root,"NotoSansMonoCJKsc-Bold.otf",700,false))));

        StringBuilder tsv = new StringBuilder("family\tstyle\ttype\ttext\tadvance\texpected\tdelta\tbounds\tfontFile\n");
        StringBuilder info = new StringBuilder("Robolectric 4.18.1; GraphicsMode.NATIVE; SDK=" + Build.VERSION.SDK_INT + "; px=" + SIZE + "\n");
        info.append("Paint shadow: ").append(org.robolectric.shadow.api.Shadow.extract(paint(families.get(0).typeface,0)).getClass().getName()).append('\n');
        for (Family f : families) {
            float grid = paint(f.typeface, Typeface.NORMAL).measureText("M");
            assertTrue("Native font measurement is non-zero", grid > 1f);
            for (int style = 0; style <= 3; style++) {
                Paint p = paint(f.typeface, style);
                Paint.FontMetrics fm = p.getFontMetrics();
                info.append(String.format(Locale.ROOT, "%s style=%d M=%.5f grid=%.5f ascent=%.5f descent=%.5f top=%.5f bottom=%.5f leading=%.5f cellH=%.0f fakeBold=%s\n", f.name,style,p.measureText("M"),grid,fm.ascent,fm.descent,fm.top,fm.bottom,fm.leading,Math.ceil(fm.descent-fm.ascent),p.isFakeBoldText()));
                for (String s : RUNS) report(tsv,f.name,style,"ascii",s,p,s.length()*grid);
                for (String s : CJK) report(tsv,f.name,style,"cjk",s,p,2*grid);
                for (String s : new String[]{"│","─","┌","█","▀","▄","😀","é"}) report(tsv,f.name,style,"symbol",s,p,Double.NaN);
            }
        }
        Files.writeString(new File(out,"measurements.tsv").toPath(),tsv,StandardCharsets.UTF_8);
        Files.writeString(new File(out,"font-metrics.txt").toPath(),info,StandardCharsets.UTF_8);
        System.out.print(info);

        StringBuilder sizes = new StringBuilder("px\tstyle\tgrid_M\tstyle_M\tmax_ascii_run_delta\tcjk_min_advance\tcjk_max_advance\tcjk_min_delta\tcjk_max_delta\n");
        Family lxgw = families.get(1);
        for (float size : new float[]{17f,24f,31f,48f}) {
            Paint regular=paint(lxgw.typeface,0); regular.setTextSize(size);
            float grid=regular.measureText("M");
            for (int style=0;style<=3;style++) {
                Paint p=paint(lxgw.typeface,style);p.setTextSize(size);
                float asciiDelta=0, cjkMin=Float.POSITIVE_INFINITY, cjkMax=0;
                for(String s:RUNS) asciiDelta=Math.max(asciiDelta,Math.abs(p.measureText(s)-s.length()*grid));
                for(String s:CJK) {float a=p.measureText(s);cjkMin=Math.min(cjkMin,a);cjkMax=Math.max(cjkMax,a);}
                sizes.append(String.format(Locale.ROOT,"%.0f\t%d\t%.6f\t%.6f\t%.6f\t%.6f\t%.6f\t%.6f\t%.6f\n",size,style,grid,p.measureText("M"),asciiDelta,cjkMin,cjkMax,cjkMin-2*grid,cjkMax-2*grid));
            }
        }
        Files.writeString(new File(out,"lxgw-size-summary.tsv").toPath(),sizes,StandardCharsets.UTF_8);
        System.out.print(sizes);

        renderComparison(families,new File(out,"native-canvas-comparison-api35.png"),((families.size()+1)/2)*800+50);
        renderComparison(families.subList(0,2),new File(out,"jetbrains-lxgw-comparison-api35.png"),800);
    }

    private static void renderComparison(List<Family> families,File destination,int height) throws Exception {
        Bitmap image = Bitmap.createBitmap(1500,height,Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(image);
        canvas.drawColor(Color.rgb(20,23,29));
        Paint title = new Paint(Paint.ANTI_ALIAS_FLAG); title.setTextSize(24); title.setColor(Color.rgb(125,210,210));
        canvas.drawText("Robolectric native graphics · Android API35 · host test",25,28,title);
        Paint caption = new Paint(title); caption.setTextSize(16);
        canvas.drawText("Font comparison, not a screenshot of the user's device",25,51,caption);
        for (int n=0;n<families.size();n++) {
            Family f=families.get(n); float ox=25+(n%2)*750, oy=80+(n/2)*800;
            canvas.drawText(f.name,ox,oy,title);
            Paint p=paint(f.typeface,Typeface.NORMAL);
            Paint.FontMetrics fm=p.getFontMetrics(); float cw=p.measureText("M"), ch=(float)Math.ceil(fm.descent-fm.ascent), baseline=-fm.ascent;
            canvas.drawText(String.format(Locale.ROOT,"32 px | cell %.2f x %.0f | glyphs on terminal grid",cw,ch),ox,oy+30,title);
            for(int row=0;row<ROWS.length;row++) drawGridRow(canvas,ROWS[row],ox,oy+50+row*ch,p,cw,ch,baseline);
            float stylesTop=oy+50+ROWS.length*ch+40;
            canvas.drawText("Bold + bold italic (same grid):",ox,stylesTop,title);
            drawGridRow(canvas,"ABC中文测试┌──┐",ox,stylesTop+20,paint(f.typeface,Typeface.BOLD),cw,ch,baseline);
            drawGridRow(canvas,"ABC中文测试└──┘",ox,stylesTop+20+ch,paint(f.typeface,Typeface.BOLD_ITALIC),cw,ch,baseline);
        }
        try(FileOutputStream stream=new FileOutputStream(destination)) {
            assertTrue(image.compress(Bitmap.CompressFormat.PNG,100,stream));
        }
        image.recycle();
    }

    private static void report(StringBuilder out,String family,int style,String kind,String text,Paint p,double expected) {
        Rect b=new Rect(); p.getTextBounds(text,0,text.length(),b);
        PositionedGlyphs glyphs=TextRunShaper.shapeTextRun(text,0,text.length(),0,text.length(),0f,0f,false,p);
        String file=glyphs.glyphCount()>0 ? String.valueOf(glyphs.getFont(0).getFile()) : "no glyphs";
        float advance=p.measureText(text);
        out.append(String.format(Locale.ROOT,"%s\t%d\t%s\t%s\t%.6f\t%.6f\t%.6f\t%s\t%s\n",family,style,kind,text,advance,expected,advance-expected,b,file));
    }

    /** Mirrors current TerminalView: printable ASCII runs batch; other graphemes occupy cells. */
    private static void drawGridRow(Canvas canvas,String text,float ox,float top,Paint p,float cw,float ch,float baseline) {
        int column=0;
        for(int offset=0;offset<text.length();) {
            int point=text.codePointAt(offset);
            if(point>32&&point<127&&!followedByMark(text,offset+1)) {
                int end=offset;
                while(end<text.length()&&text.charAt(end)>32&&text.charAt(end)<127&&!followedByMark(text,end+1))end++;
                canvas.drawText(text,offset,end,ox+column*cw,top+baseline,p);
                column+=end-offset; offset=end; continue;
            }
            int end=offset+Character.charCount(point);
            if(end<text.length()&&Character.getType(text.codePointAt(end))==Character.NON_SPACING_MARK)end+=Character.charCount(text.codePointAt(end));
            String glyph=text.substring(offset,end);
            int columns=(point>=0x2E80&&point<=0xA4CF)||(point>=0xAC00&&point<=0xD7AF)||(point>=0xFF01&&point<=0xFF60)||point>=0x1F300?2:1;
            float allowed=columns*cw, advance=p.measureText(glyph), left=ox+column*cw;
            if(advance>allowed*1.02f) {
                canvas.save();canvas.clipRect(left,top,left+allowed,top+ch);canvas.scale(allowed/advance,1,left,top+baseline);canvas.drawText(glyph,left,top+baseline,p);canvas.restore();
            } else canvas.drawText(glyph,left,top+baseline,p);
            column+=columns;offset=end;
        }
    }

    private static boolean followedByMark(String text,int next) {
        return next<text.length()&&Character.getType(text.codePointAt(next))==Character.NON_SPACING_MARK;
    }
}
