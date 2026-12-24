package org.disaster;

import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.awt.event.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.Callable;
import java.util.function.Consumer;
import org.disaster.Domain.Account;

public final class Desktop {
    private static final Color NAV=new Color(225,216,249), TEAL=Color.BLACK,
        BG=new Color(245,243,252), INK=Color.BLACK, WHITE=Color.WHITE;
    private final Service service;
    private final JFrame frame=new JFrame("Disaster Alert & Emergency Response System");
    private Account account;
    private String page="overview";
    private JPanel body;
    private javax.swing.Timer timer;
    private int generation;
    public Desktop(Service service) { this.service=service; }
    public void start() {
        try { UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName()); } catch(Exception ignored) {}
        UIManager.put("Button.background",new Color(230,222,250));
        UIManager.put("Table.rowHeight",28);
        UIManager.put("Table.selectionBackground",new Color(211,198,248));
        frame.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        frame.setMinimumSize(new Dimension(850,560)); frame.setSize(1150,730); frame.setLocationRelativeTo(null);
        login(); frame.setVisible(true);
    }
    private JPanel panel(Color color,LayoutManager layout) {
        JPanel p=new JPanel(layout); p.setBackground(color); return p;
    }
    private JLabel title(String text,int size,Color color) {
        JLabel l=new JLabel(text); l.setForeground(color); l.setFont(new Font("Segoe UI",Font.BOLD,size)); return l;
    }
    private JButton button(String text,Runnable run) {
        JButton b=new JButton(text); b.setFocusPainted(false); b.addActionListener(e->run.run()); return b;
    }
    private void error(Throwable e) {
        Throwable t=e;
        while(t.getCause()!=null) t=t.getCause();
        String message=t instanceof IllegalArgumentException?t.getMessage():"Operation failed. Check the application log and database connection.";
        t.printStackTrace();
        JOptionPane.showMessageDialog(frame,message,"Unable to complete",JOptionPane.ERROR_MESSAGE);
    }
    private <T> void work(Callable<T> task,Consumer<T> done) {
        new SwingWorker<T,Void>() {
            protected T doInBackground() throws Exception { return task.call(); }
            protected void done() { try { done.accept(get()); } catch(Exception e) { error(e); } }
        }.execute();
    }
    private void row(JPanel p,String label,JComponent input) {
        p.add(new JLabel(label)); p.add(input);
    }
    private JPanel passwordField(JPasswordField field) {
        char masked=field.getEchoChar();
        JPanel p=new JPanel(new BorderLayout(6,0));
        JToggleButton toggle=new JToggleButton("Show");
        toggle.setToolTipText("Show or hide password");
        toggle.addActionListener(e->{
            field.setEchoChar(toggle.isSelected()?'\0':masked);
            toggle.setText(toggle.isSelected()?"Hide":"Show");
        });
        p.add(field,BorderLayout.CENTER); p.add(toggle,BorderLayout.EAST);
        return p;
    }
    private JPanel form() { JPanel p=new JPanel(new GridLayout(0,1,5,7)); p.setBorder(BorderFactory.createEmptyBorder(18,18,18,18)); return p; }
    private void login() {
        generation++;
        if(timer!=null) timer.stop();
        account=null; frame.getContentPane().removeAll();
        JPanel root=panel(BG,new BorderLayout(20,20));
        JPanel hero=panel(NAV,new GridLayout(0,1,0,12));
        hero.setBorder(BorderFactory.createEmptyBorder(28,32,28,32));
        hero.add(title("◈  RESPONSE CENTER",15,Color.BLACK));
        hero.add(title("Disaster Alert & Emergency Response System",28,INK));
        hero.add(new JLabel("<html><span style='color:#000000'>Report incidents, view alerts and coordinate local response. Simulation environment.</span></html>"));
        root.add(hero,BorderLayout.NORTH);
        JTabbedPane tabs=new JTabbedPane();
        JPanel sign=form(); JComboBox<String> role=new JComboBox<>(new String[]{"Resident","Administrator"});
        JTextField email=new JTextField(); JPasswordField password=new JPasswordField();
        row(sign,"Account type",role); row(sign,"Email",email); row(sign,"Password",passwordField(password));
        sign.add(button("Sign in",()->{
            String em=email.getText(),pw=new String(password.getPassword()); boolean admin=role.getSelectedIndex()==1;
            work(()->service.login(em,pw,admin),a->{
                if(a==null) { JOptionPane.showMessageDialog(frame,"Invalid login details."); return; }
                account=a; page="overview"; dashboard();
            });
        }));
        JPanel reg=form(); JTextField name=new JTextField(),re=new JTextField(),contact=new JTextField();
        JPasswordField rp=new JPasswordField();
        row(reg,"Name",name); row(reg,"Email",re); row(reg,"Password (8–128 characters)",passwordField(rp)); row(reg,"Emergency contact",contact);
        reg.add(button("Create resident account",()->{
            String n=name.getText(),e=re.getText(),p=new String(rp.getPassword()),c=contact.getText();
            work(()->{service.register(n,e,p,c); return true;},ok->{JOptionPane.showMessageDialog(frame,"Account created. Sign in to continue.");tabs.setSelectedIndex(0);email.setText(e);});
        }));
        tabs.addTab("Sign in",sign); tabs.addTab("Register",reg);
        JPanel center=panel(BG,new GridBagLayout());
        tabs.setPreferredSize(new Dimension(440,370)); center.add(tabs);
        root.add(center,BorderLayout.CENTER);
        frame.add(root); frame.revalidate(); frame.repaint();
    }
    private void dashboard() {
        frame.getContentPane().removeAll();
        JPanel root=panel(BG,new BorderLayout());
        JPanel side=panel(NAV,new BorderLayout());
        side.setPreferredSize(new Dimension(220,0));
        JPanel identity=panel(NAV,new GridLayout(0,1,0,5));
        identity.setBorder(BorderFactory.createEmptyBorder(22,14,18,14));
        identity.add(title("◈  RESPONSE CENTER",14,Color.BLACK));
        identity.add(title(account.name(),17,INK));
        identity.add(title(account.isAdmin()?"Administrator":"Resident",12,Color.BLACK));
        side.add(identity,BorderLayout.NORTH);
        JPanel nav=panel(NAV,new GridLayout(0,1,0,3));
        for(var p:Views.pages(account)) {
            JButton b=button(p.label(),()->{page=p.key();load();});
            b.setHorizontalAlignment(SwingConstants.LEFT); b.setBackground(NAV); b.setForeground(Color.BLACK);
            nav.add(b);
        }
        JScrollPane scroll=new JScrollPane(nav); scroll.setBorder(null); side.add(scroll,BorderLayout.CENTER);
        side.add(button("Sign out",this::login),BorderLayout.SOUTH);
        root.add(side,BorderLayout.WEST); body=panel(BG,new BorderLayout(12,12));
        body.setBorder(BorderFactory.createEmptyBorder(24,24,24,24)); root.add(body,BorderLayout.CENTER);
        frame.add(root); frame.revalidate(); frame.repaint(); load();
        if(timer!=null) timer.stop();
        timer=new javax.swing.Timer(30000,e->{
            if(account!=null && (page.equals("overview") || page.equals("alerts") || page.equals("assignments"))
                && KeyboardFocusManager.getCurrentKeyboardFocusManager().getActiveWindow()!=frame) return;
            if(account!=null && (page.equals("overview") || page.equals("alerts") || page.equals("assignments"))) load();
        }); timer.start();
    }
    private void load() { load(""); }
    private void load(String area) {
        Account a=account; String current=page; int version=++generation;
        body.removeAll(); body.add(title("Loading…",20,INK),BorderLayout.NORTH); body.revalidate(); body.repaint();
        work(()->{
            service.pollNotifications();
            return current.equals("shelters") && !area.isEmpty()?service.nearby(a,area):service.rows(a,current);
        },rows->{ if(version==generation && account==a) display(current,rows,area); });
    }
    private void display(String current,java.util.List<Map<String,Object>> rows,String area) {
        body.removeAll(); Catalog.Page p=Catalog.page(current);
        JPanel top=panel(BG,new BorderLayout(0,6));
        top.add(title(p.label(),30,INK),BorderLayout.NORTH);
        JLabel sub=new JLabel((account.isAdmin()?"Administrator dashboard":"Resident dashboard")+"  ·  "+service.notificationCount()+" active alerts");
        sub.setForeground(TEAL); top.add(sub,BorderLayout.SOUTH); body.add(top,BorderLayout.NORTH);
        if(current.equals("overview")) {
            JPanel cards=panel(BG,new GridLayout(2,2,12,12));
            for(var r:rows) {
                JPanel card=panel(WHITE,new GridLayout(0,1,0,8));
                card.setBorder(BorderFactory.createEmptyBorder(24,24,24,24));
                card.add(title(String.valueOf(r.get("total")),36,TEAL));
                card.add(title(String.valueOf(r.get("metric")),16,INK)); cards.add(card);
            }
            body.add(cards,BorderLayout.CENTER);
        } else {
            JPanel center=panel(BG,new BorderLayout(8,8));
            if(current.equals("shelters")) {
                JPanel search=panel(BG,new BorderLayout(8,0)); JTextField field=new JTextField(area);
                search.add(field,BorderLayout.CENTER); search.add(button("Find by area",()->load(field.getText())),BorderLayout.EAST);
                center.add(search,BorderLayout.NORTH);
            }
            if(rows.isEmpty()) center.add(new JLabel("No records yet.",SwingConstants.CENTER),BorderLayout.CENTER);
            else {
                String[] cols=rows.get(0).keySet().toArray(String[]::new);
                DefaultTableModel model=new DefaultTableModel(Arrays.stream(cols).map(Views::label).toArray(),0) {
                    @Override public boolean isCellEditable(int r,int c) { return false; }
                };
                for(var r:rows) model.addRow(Arrays.stream(cols).map(r::get).toArray());
                JTable table=new JTable(model); table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
                for(int i=0;i<table.getColumnCount();i++) table.getColumnModel().getColumn(i).setPreferredWidth(
                    Set.of("description","instructions","event_text","details","address").contains(cols[i])?260:130);
                center.add(new JScrollPane(table),BorderLayout.CENTER);
            }
            body.add(center,BorderLayout.CENTER);
        }
        JPanel actions=panel(BG,new FlowLayout(FlowLayout.LEFT));
        for(var action:Views.actions(account,p)) actions.add(button(action.label(),()->actionDialog(action,rows)));
        if(Set.of("analytics","history","reports").contains(current)) actions.add(button("Export CSV",()->export(rows)));
        actions.add(button("Refresh",()->load(area)));
        body.add(actions,BorderLayout.SOUTH); body.revalidate(); body.repaint();
    }
    private void actionDialog(Catalog.Action action,java.util.List<Map<String,Object>> rows) {
        JPanel form=form(); Map<String,JComponent> fields=new LinkedHashMap<>();
        for(var f:action.fields()) {
            JComponent input;
            if(!f.choices().isEmpty()) input=new JComboBox<>(f.choices().toArray(String[]::new));
            else if(f.multiline()) { JTextArea t=new JTextArea(3,30); t.setLineWrap(true); t.setWrapStyleWord(true); input=t; }
            else input=new JTextField(28);
            if(action.key().equals("profile") && input instanceof JTextField text && !rows.isEmpty())
                text.setText(Objects.toString(rows.get(0).get(f.key()),""));
            fields.put(f.key(),input);
            row(form,f.label(),input instanceof JTextArea?new JScrollPane(input):input);
        }
        JScrollPane scroll=new JScrollPane(form); scroll.setPreferredSize(new Dimension(440,Math.min(470,100+action.fields().size()*65)));
        if(JOptionPane.showConfirmDialog(frame,scroll,action.label(),JOptionPane.OK_CANCEL_OPTION,JOptionPane.PLAIN_MESSAGE)!=JOptionPane.OK_OPTION) return;
        Map<String,String> values=new HashMap<>();
        fields.forEach((k,c)->values.put(k,c instanceof JTextField t?t.getText():c instanceof JTextArea t?t.getText():String.valueOf(((JComboBox<?>)c).getSelectedItem())));
        Account a=account;
        work(()->service.execute(a,action.key(),values),msg->{JOptionPane.showMessageDialog(frame,msg); if(account==a) load();});
    }
    private void export(java.util.List<Map<String,Object>> rows) {
        JFileChooser chooser=new JFileChooser(); chooser.setSelectedFile(new java.io.File(page+".csv"));
        if(chooser.showSaveDialog(frame)==JFileChooser.APPROVE_OPTION) {
            Path path=chooser.getSelectedFile().toPath();
            work(()->{Files.writeString(path,Views.csv(rows)); return true;},ok->JOptionPane.showMessageDialog(frame,"Export saved."));
        }
    }
}

