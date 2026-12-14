package com.grabsterstudios.materialx.ui.web

/**
 * X's web pages in the app's colours (D73). Most of x.com (settings, Premium, lists…) is React
 * Native Web with fixed colours in its atomic CSS and inline styles; Grok has its own classes. So
 * instead of guessing selectors, the page's colours are swapped value by value: each of X's
 * palette colours (measured on x.com in both themes, PROGRESS 2026-12-14) maps to a Material role.
 * Backgrounds and foregrounds map separately, so a white label on X's blue button still reads on
 * the app's primary.
 */
object XPalette {
    /** The app's colour roles, as ARGB ints (from the Compose colour scheme). */
    data class Roles(
        val surface: Int, val surfaceContainerLow: Int, val surfaceContainer: Int, val surfaceContainerHigh: Int,
        val onSurface: Int, val onSurfaceVariant: Int, val outlineVariant: Int,
        val primary: Int, val primaryContainer: Int,
    )

    /** One of X's colours ("r,g,b") and what it becomes as a foreground and as a background. */
    data class Entry(val from: String, val fg: Int, val bg: Int, val solidOnly: Boolean = false)

    fun entries(r: Roles, dark: Boolean): List<Entry> = buildList {
        fun add(from: String, fg: Int, bg: Int = fg, solidOnly: Boolean = false) = add(Entry(from, fg, bg, solidOnly))
        // X's blue: links and icons take primary; a blue button takes a tone its white label reads on.
        add("29,155,240", r.primary, if (dark) r.primaryContainer else r.primary)
        // The newer pages' blues (Premium's plan borders and links, Grok): the same roles.
        listOf("8,144,255", "22,128,243", "16,132,254", "0,136,255", "0,122,255", "0,111,214")
            .forEach { add(it, r.primary, if (dark) r.primaryContainer else r.primary) }
        if (dark) {
            // Pure black/white also tint shadows and scrims at low alpha: only solid ones change.
            add("0,0,0", r.surface, solidOnly = true)
            add("255,255,255", r.onSurface, solidOnly = true)
            add("231,233,234", r.onSurface)
            add("113,118,123", r.onSurfaceVariant)
            add("153,153,153", r.onSurfaceVariant)
            add("77,77,77", r.outlineVariant)
            add("22,24,28", r.surfaceContainerLow)
            add("24,24,24", r.surfaceContainer)
            add("32,35,39", r.surfaceContainerHigh)
            add("47,51,54", r.outlineVariant)
            add("51,54,57", r.outlineVariant)
        } else {
            add("255,255,255", r.surface, solidOnly = true)
            add("0,0,0", r.onSurface, solidOnly = true)
            add("15,20,25", r.onSurface)
            add("83,100,113", r.onSurfaceVariant)
            add("102,102,102", r.onSurfaceVariant)
            add("153,153,153", r.onSurfaceVariant)
            add("247,249,249", r.surfaceContainerLow)
            add("242,242,242", r.surfaceContainer)
            add("239,243,244", r.outlineVariant)
            add("229,234,236", r.outlineVariant)
            add("207,217,222", r.outlineVariant)
            add("208,219,226", r.outlineVariant)
        }
    }

    private fun rgb(argb: Int) = "${(argb shr 16) and 0xFF},${(argb shr 8) and 0xFF},${argb and 0xFF}"

    /** `{"r,g,b": ["fg r,g,b", "bg r,g,b", solidOnly]}` for the page script. */
    fun json(entries: List<Entry>): String =
        entries.joinToString(",", "{", "}") { e -> "\"${e.from}\":[\"${rgb(e.fg)}\",\"${rgb(e.bg)}\",${e.solidOnly}]" }

    /**
     * The page script: rewrites colours in every style sheet (and rules X inserts later, which is
     * how React Native Web adds them), in inline styles, and in sheets that arrive later. Each
     * rule and element is rewritten once, so a mapped colour never maps again.
     */
    fun script(mapJson: String): String = """
        (function(){
          if (window.__mxPalette) return; window.__mxPalette=true;
          var MAP=$mapJson;
          var RE=/rgba?\(\s*(\d+)\s*,\s*(\d+)\s*,\s*(\d+)\s*(?:,\s*([\d.]+)\s*)?\)|#([0-9a-fA-F]{6}|[0-9a-fA-F]{3})\b/g;
          var BG=/^(background|fill|-webkit-tap)/;
          function fix(v,bg){ return v.replace(RE,function(m,r,g,b,a,hex){
              if(hex){ if(hex.length===3) hex=hex.replace(/./g,'${'$'}&${'$'}&'); r=parseInt(hex.substr(0,2),16); g=parseInt(hex.substr(2,2),16); b=parseInt(hex.substr(4,2),16); }
              var t=MAP[r+','+g+','+b]; if(!t) return m;
              var al=a===undefined?1:parseFloat(a); if(t[2]&&al<1) return m;
              var c=bg?t[1]:t[0]; return al>=1?'rgb('+c+')':'rgba('+c+','+a+')'; }); }
          function fixStyle(st){ if(!st) return; for(var i=0;i<st.length;i++){ var p=st[i]; if(p.charAt(0)==='-'&&p.charAt(1)==='-') continue;
              var v=st.getPropertyValue(p); if(!v||(v.indexOf('rgb')<0&&v.indexOf('#')<0)) continue;
              var n=fix(v,BG.test(p)); if(n!==v) st.setProperty(p,n,st.getPropertyPriority(p)); } }
          var done=new WeakSet();
          function rule(r){ if(done.has(r)) return; done.add(r); try{ if(r.cssRules) walk(r.cssRules); if(r.style) fixStyle(r.style); }catch(e){} }
          function walk(rs){ for(var i=0;i<rs.length;i++) rule(rs[i]); }
          function sheets(){ var ss=document.styleSheets; for(var i=0;i<ss.length;i++){ var s=ss[i]; if(s.ownerNode&&(s.ownerNode.id==='mx-chrome')) continue; try{ walk(s.cssRules); }catch(e){} } }
          function hook(proto){ var ins=proto.insertRule; proto.insertRule=function(t,i){ var idx=ins.apply(this,arguments); try{ rule(this.cssRules[idx]); }catch(e){} return idx; }; }
          hook(CSSStyleSheet.prototype); if(window.CSSGroupingRule) hook(CSSGroupingRule.prototype);
          function el(e){ if(!e||e.nodeType!==1) return; var s=e.getAttribute('style'); if(s&&e.__mx!==s){ fixStyle(e.style); e.__mx=e.getAttribute('style'); } }
          var pending=false;
          var mo=new MutationObserver(function(ms){ var again=false;
            for(var i=0;i<ms.length;i++){ var m=ms[i];
              if(m.type==='attributes') el(m.target);
              else { var pt=m.target&&(m.target.nodeType===1?m.target:m.target.parentNode); if(pt&&pt.tagName==='STYLE') again=true;
                for(var j=0;j<m.addedNodes.length;j++){ var n=m.addedNodes[j]; if(n.nodeType!==1) continue;
                  if(n.tagName==='STYLE'||n.tagName==='LINK') again=true; el(n);
                  if(n.querySelectorAll) n.querySelectorAll('[style]').forEach(el); } } }
            if(again&&!pending){ pending=true; requestAnimationFrame(function(){ pending=false; sheets(); }); } });
          function start(){ sheets(); el(document.documentElement); el(document.body);
            document.querySelectorAll('[style]').forEach(el);
            mo.observe(document.documentElement,{subtree:true,childList:true,characterData:true,attributes:true,attributeFilter:['style']}); }
          if(document.documentElement) start(); else document.addEventListener('readystatechange',start,{once:true});
          document.addEventListener('DOMContentLoaded',sheets);
          document.addEventListener('load',function(e){ if(e.target&&e.target.tagName==='LINK') sheets(); },true);
        })();
    """.trimIndent()
}
