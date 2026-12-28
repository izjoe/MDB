package shop;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import javax.imageio.ImageIO;

class Preview {
    static void layout(Container root){
        if(root instanceof JScrollPane scroll && scroll.getViewport().getView() instanceof JTable t && scroll.getColumnHeader()==null)
            scroll.setColumnHeaderView(t.getTableHeader());
        root.doLayout();
        for(var c:root.getComponents())if(c instanceof Container child)layout(child);
    }
    static void save(JComponent c,String name)throws Exception{
        new File("portfolio").mkdirs();
        int w=1360,h=820;
        c.setSize(w,h);
        for(int i=0;i<3;i++)layout(c);
        var image=new BufferedImage(w,h,BufferedImage.TYPE_INT_RGB);
        Graphics2D g=image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
        c.printAll(g);g.dispose();
        ImageIO.write(image,"png",new File("portfolio/"+name+".png"));
    }
    public static void main(String[] args)throws Exception{
        Theme.install();
        SwingUtilities.invokeAndWait(()->{
            try(var review=FlowTest.open(3);var sales=FlowTest.open(0)){
                save(new App(false).panel,"login");
                var workspace=new Workspace(review,()->{});
                save(workspace,"dashboard");
                workspace.reports.pages.setSelectedIndex(2);save(workspace,"history");
                workspace.reports.pages.setSelectedIndex(5);save(workspace,"audit");
                var orders=new Workspace(sales,()->{});
                orders.tabs.setSelectedIndex(orders.grids.indexOf(orders.orders));
                save(orders,"orders");
            }catch(Exception e){throw new RuntimeException(e);}
        });
    }
}
