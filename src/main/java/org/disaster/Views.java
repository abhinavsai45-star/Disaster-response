package org.disaster;

import java.util.*;
import org.disaster.Domain.Account;

public final class Views {
    private Views() {}
    public static List<Catalog.Action> actions(Account a,Catalog.Page p) {
        return p.actions().stream().filter(x->(!x.admin() || a.isAdmin()) &&
            !(a.isAdmin() && Set.of("profile","report","request").contains(x.key()))).toList();
    }
    public static List<Catalog.Page> pages(Account a) {
        return Catalog.PAGES.stream().filter(p->!p.admin() || a.isAdmin()).toList();
    }
    public static String label(String s) {
        String x=s.replace('_',' ');
        return x.isEmpty()?x:Character.toUpperCase(x.charAt(0))+x.substring(1);
    }
    public static String csv(List<Map<String,Object>> rows) {
        if(rows.isEmpty()) return "";
        StringBuilder b=new StringBuilder();
        b.append(String.join(",",rows.get(0).keySet())).append("\r\n");
        for(var row:rows) {
            StringJoiner j=new StringJoiner(",");
            for(Object value:row.values()) {
                String s=Objects.toString(value,"");
                if(!s.isEmpty() && "=+-@\t\r".indexOf(s.charAt(0))>=0) s="'"+s;
                j.add("\""+s.replace("\"","\"\"")+"\"");
            }
            b.append(j).append("\r\n");
        }
        return b.toString();
    }
    public static String esc(Object v) {
        return Objects.toString(v,"").replace("&","&amp;").replace("<","&lt;").replace(">","&gt;")
            .replace("\"","&quot;").replace("'","&#39;");
    }
}

