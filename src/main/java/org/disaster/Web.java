package org.disaster;

import com.sun.net.httpserver.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import org.disaster.Domain.Account;
import static org.disaster.Views.*;

public final class Web {
    private record Session(Account account,String token,long created) {}
    private final ConcurrentHashMap<String,Session> sessions=new ConcurrentHashMap<>();
    private final Service service;
    private final HttpServer server;
    private final ExecutorService executor=Executors.newFixedThreadPool(8);
    private Web(Service service,int port,String host) throws IOException {
        this.service=service;
        server=HttpServer.create(new InetSocketAddress(host,port),0);
        server.createContext("/",this::handle);
        server.setExecutor(executor);
    }
    public static void start(Service service,int port,String host) throws IOException {
        Web web=new Web(service,port,host);
        web.server.start();
        Runtime.getRuntime().addShutdownHook(new Thread(()->{web.server.stop(0);web.executor.shutdownNow();}));
        System.out.println((host.equals("127.0.0.1")?"Local web interface: ":"Web service listening: ")+"http://"+(host.equals("0.0.0.0")?"127.0.0.1":host)+":"+web.server.getAddress().getPort()+"/");
    }
    private String newSession(Account account,HttpExchange x) {
        String key=UUID.randomUUID().toString();
        sessions.put(key,new Session(account,UUID.randomUUID().toString(),System.currentTimeMillis()));
        x.getResponseHeaders().add("Set-Cookie","disaster_session="+key+"; Path=/; HttpOnly; SameSite=Strict");
        return key;
    }
    private String key(HttpExchange x) {
        String cookie=x.getRequestHeaders().getFirst("Cookie");
        if(cookie!=null) for(String part:cookie.split(";")) {
            String[] kv=part.trim().split("=",2);
            if(kv.length==2 && kv[0].equals("disaster_session")) return kv[1];
        }
        return "";
    }
    private static Map<String,String> parse(String s) {
        Map<String,String> m=new HashMap<>();
        if(s!=null && !s.isEmpty()) for(String item:s.split("&")) {
            String[] kv=item.split("=",2);
            m.put(URLDecoder.decode(kv[0],StandardCharsets.UTF_8),
                kv.length>1?URLDecoder.decode(kv[1],StandardCharsets.UTF_8):"");
        }
        return m;
    }
    private static void send(HttpExchange x,int code,String type,String body) throws IOException {
        byte[] data=body.getBytes(StandardCharsets.UTF_8);
        x.getResponseHeaders().set("Content-Type",type+"; charset=utf-8");
        x.getResponseHeaders().set("Cache-Control","no-store");
        x.sendResponseHeaders(code,data.length);
        try(OutputStream out=x.getResponseBody()) { out.write(data); }
    }
    private static void redirect(HttpExchange x,String path) throws IOException {
        x.getResponseHeaders().set("Location",path); x.sendResponseHeaders(303,-1); x.close();
    }
    private void handle(HttpExchange x) throws IOException {
        try {
            String path=x.getRequestURI().getPath();
            if(path.equals("/style.css")) {
                try(InputStream in=Web.class.getResourceAsStream("/style.css")) {
                    send(x,200,"text/css",new String(Objects.requireNonNull(in).readAllBytes(),StandardCharsets.UTF_8));
                } return;
            }
            String k=key(x);
            Session s=sessions.get(k.isEmpty()?"missing":k);
            if(s!=null && System.currentTimeMillis()-s.created()>8*60*60*1000L) { sessions.remove(k); s=null; }
            if(s==null) { k=newSession(null,x); s=sessions.get(k); }
            if(x.getRequestMethod().equals("POST")) {
                byte[] bytes=x.getRequestBody().readNBytes(16385);
                if(bytes.length>16384) { send(x,413,"text/plain","Form too large"); return; }
                Map<String,String> m=parse(new String(bytes,StandardCharsets.UTF_8));
                if(!s.token().equals(m.get("token"))) { send(x,400,"text/plain","Form expired. Reload the page."); return; }
                if(path.equals("/login")) {
                    Account a=service.login(m.get("email"),m.get("password"),"ADMIN".equals(m.get("role")));
                    if(a==null) throw new IllegalArgumentException("Invalid login details.");
                    sessions.remove(k); newSession(a,x); redirect(x,"/"); return;
                }
                if(path.equals("/register")) {
                    service.register(m.get("name"),m.get("email"),m.get("password"),m.get("contact"));
                    redirect(x,"/?registered=1"); return;
                }
                if(path.equals("/logout")) { sessions.remove(k); newSession(null,x); redirect(x,"/"); return; }
                if(path.equals("/action") && s.account()!=null) {
                    String action=m.get("action");
                    String result=service.execute(s.account(),action,m);
                    String page=Catalog.PAGES.stream().filter(p->p.actions().stream().anyMatch(a->a.key().equals(action))).findFirst().orElseThrow().key();
                    redirect(x,"/?page="+page+"&ok="+URLEncoder.encode(result,StandardCharsets.UTF_8)); return;
                }
                send(x,403,"text/plain","Sign in first."); return;
            }
            if(!x.getRequestMethod().equals("GET")) { send(x,405,"text/plain","Method not allowed"); return; }
            if(!path.equals("/") && !path.equals("/export")) { send(x,404,"text/plain","Not found"); return; }
            Map<String,String> q=parse(x.getRequestURI().getRawQuery());
            Account a=s.account();
            if(a!=null && !service.current(a)) { sessions.remove(k); newSession(null,x); redirect(x,"/"); return; }
            if(path.equals("/export")) {
                if(a==null) { send(x,403,"text/plain","Sign in first."); return; }
                String page=q.getOrDefault("page","analytics");
                if(!Set.of("analytics","history","reports").contains(page)) throw new IllegalArgumentException("Invalid export.");
                x.getResponseHeaders().set("Content-Disposition","attachment; filename="+page+".csv");
                send(x,200,"text/csv",csv(service.rows(a,page))); return;
            }
            send(x,200,"text/html",render(s,q));
        } catch(IllegalArgumentException e) {
            send(x,400,"text/html","<!doctype html><meta charset=utf-8><link rel=stylesheet href=/style.css><main class=error><h2>Unable to complete request</h2><p>"+esc(e.getMessage())+"</p><a href=/>Return to dashboard</a></main>");
        } catch(Exception e) {
            e.printStackTrace();
            send(x,500,"text/plain","Application error. Check the server log.");
        }
    }
    private static String hidden(Session s) { return "<input type=hidden name=token value='"+esc(s.token())+"'>"; }
    private static String passwordField(String id,String autocomplete,String extra) {
        return "<div class='password-group'><label for='"+id+"'>Password</label>"+
            "<div class='password-field'><input id='"+id+"' name='password' type='password' autocomplete='"+autocomplete+"' required "+extra+">"+
            "<button type='button' class='password-toggle' aria-controls='"+id+"' aria-pressed='false'>Show</button></div></div>";
    }
    private static final String PASSWORD_TOGGLE = """
        <script>
        document.querySelectorAll('.password-toggle').forEach(button => {
          button.addEventListener('click', () => {
            const field = document.getElementById(button.getAttribute('aria-controls'));
            const show = field.type === 'password';
            field.type = show ? 'text' : 'password';
            button.textContent = show ? 'Hide' : 'Show';
            button.setAttribute('aria-pressed', String(show));
          });
        });
        </script>
        """;
    private String render(Session s,Map<String,String> q) throws Exception {
        Account a=s.account();
        StringBuilder b=new StringBuilder("<!doctype html><html lang=en><head><meta charset=utf-8><meta name=viewport content='width=device-width,initial-scale=1'><title>Disaster Response</title><link rel=stylesheet href=/style.css></head><body>");
        b.append("<header><span class=brand><span class=brand-mark aria-hidden=true>◈</span> RESPONSE CENTER</span><span>Disaster Alert &amp; Emergency Response System</span></header>");
        if(a==null) {
            b.append("<main class=landing><section class=hero><div class=eyebrow>EMERGENCY OPERATIONS</div><h1>Disaster Alert &amp; Emergency Response</h1><p>Report incidents, view alerts and coordinate local response.</p><p class=muted>Simulation environment. For immediate danger, contact local emergency services.</p><div class=feature-tags><span>Incident reporting</span><span>Emergency alerts</span><span>Shelter locator</span></div></section>");
            if(q.containsKey("registered")) b.append("<p class=notice>Registration complete. Please sign in.</p>");
            b.append("<div class=grid><section class=card><h2>Sign in</h2><form method=post action=/login>").append(hidden(s))
              .append("<label>Account type<select name=role><option>RESIDENT</option><option>ADMIN</option></select></label><label>Email<input name=email type=email required></label>"+passwordField("login-password","current-password","")+"<button>Sign in</button></form></section>");
            b.append("<section class=card><h2>Register as a resident</h2><form method=post action=/register>").append(hidden(s))
              .append("<label>Name<input name=name required maxlength=120></label><label>Email<input name=email type=email required maxlength=190></label>"+passwordField("register-password","new-password","minlength=8 maxlength=128")+"<label>Emergency contact<input name=contact required maxlength=120></label><button>Create account</button></form></section></div></main>");
            return b.append(PASSWORD_TOGGLE).append("</body></html>").toString();
        }
        String page=q.getOrDefault("page","overview");
        Catalog.Page p=Catalog.page(page);
        if(p.admin() && !a.isAdmin()) throw new IllegalArgumentException("Access denied.");
        b.append("<div class=shell><aside><div class=eyebrow>WORKSPACE</div><p class=identity>").append(esc(a.name())).append("<small>").append(a.isAdmin()?"Administrator":"Resident").append("</small></p><nav>");
        for(var item:Views.pages(a)) b.append("<a class='").append(item.key().equals(page)?"selected":"").append("' href='/?page=").append(item.key()).append("'>").append(esc(item.label())).append("</a>");
        b.append("</nav><form method=post action=/logout>").append(hidden(s)).append("<button class=secondary>Sign out</button></form></aside><main>");
        b.append("<div class=eyebrow>").append(a.isAdmin()?"ADMINISTRATOR DASHBOARD":"RESIDENT DASHBOARD").append("</div><h1>").append(esc(p.label())).append("</h1>");
        if(q.containsKey("ok")) b.append("<p class=notice>").append(esc(q.get("ok"))).append("</p>");
        if(page.equals("overview")) b.append("<p class=muted>Current operational snapshot. Open a section to manage or view details.</p>");
        if(page.equals("shelters")) b.append("<form class=search method=get><input type=hidden name=page value=shelters><input name=area placeholder='Search area or address' value='").append(esc(q.get("area"))).append("'><button>Find shelters</button><a href='/?page=shelters'>Clear</a></form>");
        var rows=page.equals("shelters") && q.containsKey("area")?service.nearby(a,q.get("area")):service.rows(a,page);
        if(page.equals("overview")) {
            b.append("<div class=metrics>");
            for(var r:rows) b.append("<div class=card><strong>").append(esc(r.get("total"))).append("</strong><span>").append(esc(r.get("metric"))).append("</span></div>");
            b.append("</div>");
        } else {
            b.append("<section class=card><div class=tablewrap><table>");
            if(rows.isEmpty()) b.append("<p class=muted>No records yet.</p>");
            else {
                b.append("<thead><tr>");
                for(String col:rows.get(0).keySet()) b.append("<th>").append(esc(label(col))).append("</th>");
                b.append("</tr></thead><tbody>");
                for(var r:rows) {
                    b.append("<tr>"); for(Object v:r.values()) b.append("<td>").append(esc(v)).append("</td>"); b.append("</tr>");
                }
                b.append("</tbody>");
            }
            b.append("</table></div></section>");
            if(Set.of("analytics","history","reports").contains(page)) b.append("<p><a href='/export?page=").append(page).append("'>Download CSV</a></p>");
        }
        for(var action:Views.actions(a,p)) {
            b.append("<details class=card><summary>").append(esc(action.label())).append("</summary><form method=post action=/action>").append(hidden(s))
                .append("<input type=hidden name=action value='").append(action.key()).append("'>");
            for(var f:action.fields()) {
                b.append("<label>").append(esc(f.label()));
                String initial="";
                if(action.key().equals("profile") && !rows.isEmpty()) initial=Objects.toString(rows.get(0).get(f.key()),"");
                if(!f.choices().isEmpty()) {
                    b.append("<select name='").append(f.key()).append("'>");
                    for(String option:f.choices()) b.append("<option>").append(esc(option)).append("</option>");
                    b.append("</select>");
                } else if(f.multiline()) b.append("<textarea name='").append(f.key()).append("' rows=3></textarea>");
                else b.append("<input name='").append(f.key()).append("' value='").append(esc(initial)).append("'>");
                b.append("</label>");
            }
            b.append("<button>").append(esc(action.label())).append("</button></form></details>");
        }
        b.append("<footer>Local simulation · Refresh to see current records</footer></main></div>");
        if(Set.of("overview","alerts","assignments").contains(page))
            b.append("<script>setTimeout(()=>location.reload(),30000)</script>");
        return b.append("</body></html>").toString();
    }
}

