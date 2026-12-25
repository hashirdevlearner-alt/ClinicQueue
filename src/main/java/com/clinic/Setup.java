package com.clinic;
import jakarta.servlet.*;
import jakarta.servlet.annotation.WebListener;
import java.sql.*;
@WebListener public class Setup implements ServletContextListener {
    public void contextInitialized(ServletContextEvent event){
        // Optional first-run account creation; never reset existing passwords.
        try(Connection c=Db.open()){
            seed(c,"admin","ADMIN",System.getenv("CLINIC_ADMIN_PASSWORD"));
            seed(c,"reception","RECEPTIONIST",System.getenv("CLINIC_RECEPTION_PASSWORD"));
        }catch(Exception e){event.getServletContext().log("Clinic database initialization failed. Check README and database settings.",e);}
    }
    private void seed(Connection c,String user,String role,String password) throws Exception {
        if(password!=null && password.length()>=10 && Db.one(c,"SELECT id FROM users WHERE username=?",user)==null)
            Db.update(c,"INSERT INTO users(username,password_hash,role) VALUES(?,?,?)",user,Passwords.hash(password),role);
    }
}
