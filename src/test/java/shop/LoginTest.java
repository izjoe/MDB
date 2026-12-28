package shop;

import java.awt.*;
import java.nio.file.*;
import javax.swing.*;

public class LoginTest {
    static <T> T find(Container root,Class<T> kind){
        for(Component child:root.getComponents()){
            if(child instanceof JComboBox && kind==JButton.class) continue;
            if(kind.isInstance(child)) return kind.cast(child);
            if(child instanceof Container c){
                T match=find(c,kind);
                if(match!=null) return match;
            }
        }
        return null;
    }

    static App app;
    static boolean ready;
    public static void main(String[] args)throws Exception{
        Theme.install();
        SwingUtilities.invokeAndWait(()->app=new App(false));
        for(int index:new int[]{2,0,1,3}){
            String name=Catalog.USERS[index];
            String pw=Files.readString(Path.of(".local",name)).strip();
            SwingUtilities.invokeAndWait(()->{
                find(app.panel,JComboBox.class).setSelectedIndex(index);
                find(app.panel,JPasswordField.class).setText(pw);
                find(app.panel,JButton.class).doClick();
            });
            for(int n=0;n<200;n++){
                SwingUtilities.invokeAndWait(()->ready=app.session!=null);
                if(ready) break;
                Thread.sleep(100);
            }
            SwingUtilities.invokeAndWait(()->{
                if(app.session==null || !name.equals(app.session.user) ||
                   app.roles.getSelectedIndex()!=index || find(app.panel,JTable.class).getRowCount()<2)
                    throw new AssertionError(name+" failed");
                find(find(app.panel,Workspace.class),JButton.class).doClick();
                if(app.session!=null || find(app.panel,JTable.class)!=null ||
                   find(app.panel,JPasswordField.class).getPassword().length!=0)
                    throw new AssertionError("Session retained");
                System.out.println("Swing OK "+name+" / "+Sale.ROLES[index]);
            });
        }
    }
}
