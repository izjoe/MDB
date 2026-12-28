package shop;

import java.sql.*;
import java.nio.file.*;
import java.util.*;

final class Catalog implements AutoCloseable {
    static final String[] USERS={"SHOP_SALES","SHOP_FINANCE","SHOP_MANAGER","SHOP_REVIEW"};
    static final String URL="jdbc:oracle:thin:@//127.0.0.1:15219/FREEPDB1";
    record Item(int id,String name,long price){}
    private final Connection db;
    final String user;
    final String role;

    private Catalog(Connection db,String user,String role){
        this.db=db;
        this.user=user;
        this.role=role;
    }

    static Catalog login(String user,String password) throws SQLException {
        if(!Arrays.asList(USERS).contains(user)) throw new SQLException("Unknown account", "28000");
        Properties props=new Properties();
        props.setProperty("user",user);
        props.setProperty("password",password);
        props.setProperty("oracle.net.CONNECT_TIMEOUT","5000");
        props.setProperty("oracle.jdbc.ReadTimeout","15000");
        Connection db=DriverManager.getConnection(URL,props);
        try {
            db.setAutoCommit(false);
            String sql="""
                select sys_context('USERENV','SESSION_USER'), role
                from session_roles
                where role in ('R_SHOP_SALES','R_SHOP_FINANCE','R_SHOP_MANAGER','R_SHOP_REVIEW')
                """;
            try(PreparedStatement p=db.prepareStatement(sql); ResultSet r=p.executeQuery()){
                if(!r.next() || !user.equals(r.getString(1)) || !("R_"+user).equals(r.getString(2)) || r.next())
                    throw new SQLException("Unexpected account or role","28000");
                return new Catalog(db,user,"R_"+user);
            }
        } catch(SQLException ex){
            db.close();
            throw ex;
        }
    }

    List<Item> items() throws SQLException {
        List<Item> result=new ArrayList<>();
        String sql="select product_id,name,price from shop_owner.catalog order by product_id";
        try(PreparedStatement p=db.prepareStatement(sql); ResultSet r=p.executeQuery()){
            while(r.next()) result.add(new Item(r.getInt(1),r.getString(2),r.getLong(3)));
        }
        return result;
    }

    List<String[]> query(String sql,Object... args) throws SQLException {
        List<String[]> data=new ArrayList<>();
        try(PreparedStatement p=db.prepareStatement(sql)){
            for(int i=0;i<args.length;i++) p.setObject(i+1,args[i]);
            try(ResultSet r=p.executeQuery()){
                while(r.next()){
                    String[] row=new String[r.getMetaData().getColumnCount()];
                    for(int i=0;i<row.length;i++) row[i]=Objects.toString(r.getString(i+1),"");
                    data.add(row);
                }
            }
        }
        return data;
    }

    enum Action {
        PRODUCT("save_product",4), REMOVE("remove_product",1), CUSTOMER("save_customer",3),
        ORDER("save_order",4), CONFIRM("confirm_order",2), COLLECT("collect_payment",2),
        REQUEST("request_refund",3), DECIDE("decide_refund",2), PAY("pay_refund",1);
        final String call;
        Action(String proc,int count){
            call="{call shop_owner."+proc+"("+String.join(",",Collections.nCopies(count,"?"))+")}";
        }
    }

    long execute(Action action,Object... args) throws SQLException {
        try(CallableStatement p=db.prepareCall(action.call)){
            for(int i=0;i<args.length;i++){
                if(i==0 && args[i]==null) p.setNull(1,Types.NUMERIC);
                else if(action==Action.ORDER && i==3) p.setClob(4,new java.io.StringReader((String)args[i]));
                else p.setObject(i+1,args[i]);
            }
            if(action==Action.ORDER) p.registerOutParameter(1,Types.NUMERIC);
            p.execute();
            return action==Action.ORDER?p.getLong(1):0;
        }
    }
    void commit() throws SQLException { db.commit(); }
    void rollback() throws SQLException { db.rollback(); }
    long save(Action action,Object... args) throws SQLException {
        try{
            long id=execute(action,args);
            commit();
            return id;
        } catch(SQLException | RuntimeException ex){
            try {rollback();} catch(SQLException failure){ex.addSuppressed(failure);}
            throw ex;
        }
    }

    public void close() throws SQLException {
        try { db.rollback(); } finally { db.close(); }
    }

    static void check() throws Exception {
        for(String u:USERS){
            Catalog session=login(u,Files.readString(Path.of(".local",u)).strip());
            try(session){
                List<Item> rows=session.items();
                if(!rows.containsAll(App.sample)) throw new AssertionError("Sai dữ liệu mẫu: "+rows);
                System.out.printf("%s | %s | SELECT OK (%d) | ",u,session.role,rows.size());
                try(Statement s=session.db.createStatement()){
                    s.executeUpdate("update shop_owner.products set price=price where 1=0");
                    throw new AssertionError("Quyền UPDATE thừa");
                } catch(SQLException ex){
                    if(ex.getErrorCode()!=942 && ex.getErrorCode()!=1031) throw ex;
                    System.out.printf("UPDATE denied ORA-%05d | ",ex.getErrorCode());
                }
            }
            if(!session.db.isClosed()) throw new AssertionError("Phiên chưa đóng");
            System.out.println("logout OK");
        }
    }
}
