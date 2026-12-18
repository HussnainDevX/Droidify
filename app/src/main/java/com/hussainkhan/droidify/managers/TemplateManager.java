package com.hussainkhan.droidify.managers;

import com.hussainkhan.droidify.models.TemplateItem;

import java.util.ArrayList;
import java.util.List;

public class TemplateManager {

    public static List<TemplateItem> getTemplates() {
        List<TemplateItem> list = new ArrayList<>();

        TemplateItem blank = new TemplateItem(
                "blank",
                "Blank Starter",
                "Clean HTML5, CSS3 & JS mobile starter with responsive viewport",
                "Starter",
                "Basic",
                "#1919C8"
        );
        blank.files.put("index.html",
                "<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n" +
                        "  <meta charset=\"UTF-8\">\n" +
                        "  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n" +
                        "  <title>My Droidify App</title>\n" +
                        "  <link rel=\"stylesheet\" href=\"css/style.css\">\n" +
                        "</head>\n<body>\n" +
                        "  <main class=\"card\">\n" +
                        "    <span class=\"badge\">Offline Ready</span>\n" +
                        "    <h1>Hello Droidify!</h1>\n" +
                        "    <p>Build native Android APKs and AABs from HTML, CSS & JavaScript.</p>\n" +
                        "    <button id=\"tapBtn\">Test Interaction</button>\n" +
                        "    <p id=\"status\" class=\"status\"></p>\n" +
                        "  </main>\n" +
                        "  <script src=\"js/app.js\"></script>\n" +
                        "</body>\n</html>\n");
        blank.files.put("css/style.css",
                "* { box-sizing: border-box; margin: 0; padding: 0; font-family: system-ui, sans-serif; }\n" +
                        "body { min-height: 100vh; display: flex; align-items: center; justify-content: center; background: #EEF2FF; padding: 20px; color: #172033; }\n" +
                        ".card { background: #fff; padding: 28px; border-radius: 24px; max-width: 420px; width: 100%; box-shadow: 0 12px 30px rgba(25,25,200,0.1); text-align: center; }\n" +
                        ".badge { display: inline-block; background: #E0F7FF; color: #1919C8; font-weight: 700; font-size: 12px; padding: 6px 12px; border-radius: 99px; margin-bottom: 14px; }\n" +
                        "h1 { font-size: 26px; margin-bottom: 10px; }\n" +
                        "p { color: #64748B; line-height: 1.5; margin-bottom: 18px; }\n" +
                        "button { width: 100%; padding: 14px; border: 0; border-radius: 14px; background: linear-gradient(135deg, #1919C8, #35BCEB); color: #fff; font-weight: 700; font-size: 15px; }\n" +
                        ".status { margin-top: 14px; font-weight: 600; color: #20B86A; }\n");
        blank.files.put("js/app.js",
                "let taps = 0;\n" +
                        "document.getElementById('tapBtn').addEventListener('click', () => {\n" +
                        "  taps++;\n" +
                        "  document.getElementById('status').textContent = `Button tapped ${taps} time(s)!`;\n" +
                        "});\n");
        list.add(blank);

        TemplateItem shop = new TemplateItem(
                "ecommerce",
                "ShopKart Store",
                "Modern mobile storefront with category filter, cart counter & localStorage",
                "E-Commerce",
                "Popular",
                "#2829E8"
        );
        shop.files.put("index.html",
                "<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n" +
                        "  <meta charset=\"UTF-8\">\n" +
                        "  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n" +
                        "  <title>ShopKart</title>\n" +
                        "  <link rel=\"stylesheet\" href=\"css/style.css\">\n" +
                        "</head>\n<body>\n" +
                        "  <header class=\"topbar\">\n" +
                        "    <div><h2>ShopKart</h2><small>Offline Mobile Store</small></div>\n" +
                        "    <div class=\"cart-pill\">Cart (<span id=\"cartCount\">0</span>)</div>\n" +
                        "  </header>\n" +
                        "  <section class=\"banner\">\n" +
                        "    <span class=\"tag\">FLASH SALE</span>\n" +
                        "    <h1>50% OFF Tech & Style</h1>\n" +
                        "    <p>Works smoothly offline with local cart persistence.</p>\n" +
                        "  </section>\n" +
                        "  <div class=\"chips\">\n" +
                        "    <button class=\"chip active\" data-cat=\"all\">All</button>\n" +
                        "    <button class=\"chip\" data-cat=\"tech\">Tech</button>\n" +
                        "    <button class=\"chip\" data-cat=\"fashion\">Fashion</button>\n" +
                        "  </div>\n" +
                        "  <section id=\"grid\" class=\"grid\"></section>\n" +
                        "  <script src=\"js/app.js\"></script>\n" +
                        "</body>\n</html>\n");
        shop.files.put("css/style.css",
                "* { box-sizing: border-box; margin: 0; padding: 0; font-family: system-ui, sans-serif; }\n" +
                        "body { background: #EEF2FF; color: #172033; padding: 16px; }\n" +
                        ".topbar { display: flex; justify-content: space-between; align-items: center; margin-bottom: 16px; }\n" +
                        ".cart-pill { background: #1919C8; color: #fff; padding: 8px 14px; border-radius: 99px; font-weight: 700; font-size: 13px; }\n" +
                        ".banner { background: linear-gradient(135deg, #1919C8, #35BCEB); color: #fff; padding: 22px; border-radius: 22px; margin-bottom: 16px; }\n" +
                        ".tag { background: rgba(255,255,255,0.2); padding: 4px 10px; border-radius: 99px; font-size: 11px; font-weight: 700; }\n" +
                        ".banner h1 { margin: 10px 0 6px; font-size: 22px; }\n" +
                        ".chips { display: flex; gap: 8px; margin-bottom: 14px; }\n" +
                        ".chip { border: 0; padding: 8px 16px; border-radius: 99px; background: #fff; color: #172033; font-weight: 600; }\n" +
                        ".chip.active { background: #1919C8; color: #fff; }\n" +
                        ".grid { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }\n" +
                        ".item { background: #fff; padding: 14px; border-radius: 18px; box-shadow: 0 6px 16px rgba(0,0,0,0.05); }\n" +
                        ".item h3 { font-size: 15px; margin-bottom: 4px; }\n" +
                        ".price { color: #1919C8; font-weight: 800; margin-bottom: 10px; }\n" +
                        ".add-btn { width: 100%; border: 0; padding: 9px; border-radius: 10px; background: #2829E8; color: #fff; font-weight: 600; }\n");
        shop.files.put("js/app.js",
                "const products = [\n" +
                        "  { id: 1, name: 'Pulse Buds', price: '$49', cat: 'tech' },\n" +
                        "  { id: 2, name: 'Aero Jacket', price: '$79', cat: 'fashion' },\n" +
                        "  { id: 3, name: 'Smart Watch', price: '$129', cat: 'tech' },\n" +
                        "  { id: 4, name: 'Urban Pack', price: '$59', cat: 'fashion' }\n" +
                        "];\n" +
                        "let cart = Number(localStorage.getItem('shop_cart') || 0);\n" +
                        "document.getElementById('cartCount').textContent = cart;\n" +
                        "function render(cat) {\n" +
                        "  const list = cat === 'all' ? products : products.filter(p => p.cat === cat);\n" +
                        "  document.getElementById('grid').innerHTML = list.map(p => `\n" +
                        "    <div class=\"item\"><h3>${p.name}</h3><div class=\"price\">${p.price}</div>\n" +
                        "    <button class=\"add-btn\" onclick=\"addCart()\">Add to Cart</button></div>`).join('');\n" +
                        "}\n" +
                        "window.addCart = () => { cart++; localStorage.setItem('shop_cart', cart); document.getElementById('cartCount').textContent = cart; };\n" +
                        "document.querySelectorAll('.chip').forEach(btn => btn.onclick = () => {\n" +
                        "  document.querySelectorAll('.chip').forEach(b => b.classList.remove('active'));\n" +
                        "  btn.classList.add('active'); render(btn.dataset.cat);\n" +
                        "});\n" +
                        "render('all');\n");
        list.add(shop);

        TemplateItem portfolio = new TemplateItem(
                "portfolio",
                "Developer Portfolio",
                "Showcase bio, skills, projects and contact links in a sleek card UI",
                "Portfolio",
                "Pro",
                "#35BCEB"
        );
        portfolio.files.put("index.html",
                "<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n" +
                        "  <meta charset=\"UTF-8\">\n" +
                        "  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n" +
                        "  <title>Developer Portfolio</title>\n" +
                        "  <link rel=\"stylesheet\" href=\"css/style.css\">\n" +
                        "</head>\n<body>\n" +
                        "  <div class=\"hero\">\n" +
                        "    <div class=\"avatar\">HK</div>\n" +
                        "    <h1>Hussain Khan</h1>\n" +
                        "    <p>Android & Mobile Web Architect</p>\n" +
                        "  </div>\n" +
                        "  <section class=\"card\">\n" +
                        "    <h3>Core Stack</h3>\n" +
                        "    <div class=\"tags\"><span>Java</span><span>Android SDK</span><span>HTML5</span><span>CSS3</span><span>JS</span></div>\n" +
                        "  </section>\n" +
                        "  <section class=\"card\">\n" +
                        "    <h3>Featured Work</h3>\n" +
                        "    <p>Droidify Offline Android App Builder & Release Pipeline.</p>\n" +
                        "  </section>\n" +
                        "</body>\n</html>\n");
        portfolio.files.put("css/style.css",
                "body { margin: 0; padding: 20px; background: #EEF2FF; font-family: system-ui, sans-serif; color: #172033; }\n" +
                        ".hero { background: linear-gradient(135deg, #1919C8, #35BCEB); color: #fff; padding: 28px; border-radius: 24px; text-align: center; margin-bottom: 16px; }\n" +
                        ".avatar { width: 64px; height: 64px; border-radius: 50%; background: rgba(255,255,255,0.22); display: inline-flex; align-items: center; justify-content: center; font-weight: 800; font-size: 22px; margin-bottom: 10px; }\n" +
                        ".card { background: #fff; border-radius: 20px; padding: 18px; margin-bottom: 12px; box-shadow: 0 4px 14px rgba(0,0,0,0.05); }\n" +
                        ".tags { display: flex; flex-wrap: wrap; gap: 8px; margin-top: 10px; }\n" +
                        ".tags span { background: #EEF2FF; color: #1919C8; padding: 6px 12px; border-radius: 99px; font-weight: 600; font-size: 13px; }\n");
        portfolio.files.put("js/app.js", "console.log('Portfolio template loaded');\n");
        list.add(portfolio);

        TemplateItem tasks = new TemplateItem(
                "tasks",
                "Task & Habit Tracker",
                "Interactive offline todo list with persistent localStorage & progress bar",
                "Productivity",
                "Offline",
                "#20B86A"
        );
        tasks.files.put("index.html",
                "<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n" +
                        "  <meta charset=\"UTF-8\">\n" +
                        "  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">\n" +
                        "  <title>Daily Tasks</title>\n" +
                        "  <link rel=\"stylesheet\" href=\"css/style.css\">\n" +
                        "</head>\n<body>\n" +
                        "  <div class=\"card\">\n" +
                        "    <h2>Daily Focus</h2>\n" +
                        "    <div class=\"input-row\">\n" +
                        "      <input id=\"taskInput\" placeholder=\"Add a task...\" />\n" +
                        "      <button id=\"addBtn\">Add</button>\n" +
                        "    </div>\n" +
                        "    <ul id=\"taskList\"></ul>\n" +
                        "  </div>\n" +
                        "  <script src=\"js/app.js\"></script>\n" +
                        "</body>\n</html>\n");
        tasks.files.put("css/style.css",
                "body { margin: 0; padding: 18px; background: #EEF2FF; font-family: system-ui, sans-serif; }\n" +
                        ".card { background: #fff; padding: 20px; border-radius: 22px; }\n" +
                        ".input-row { display: flex; gap: 8px; margin: 14px 0; }\n" +
                        "input { flex: 1; padding: 12px; border: 1px solid #DCE3F5; border-radius: 12px; }\n" +
                        "button { border: 0; padding: 12px 18px; border-radius: 12px; background: #1919C8; color: #fff; font-weight: 700; }\n" +
                        "ul { list-style: none; padding: 0; }\n" +
                        "li { padding: 12px; background: #F4F7FF; border-radius: 12px; margin-bottom: 8px; display: flex; justify-content: space-between; }\n");
        tasks.files.put("js/app.js",
                "let tasks = JSON.parse(localStorage.getItem('droidify_tasks') || '[\"Design UI\",\"Build APK\",\"Sign AAB\"]');\n" +
                        "const list = document.getElementById('taskList');\n" +
                        "function render() {\n" +
                        "  localStorage.setItem('droidify_tasks', JSON.stringify(tasks));\n" +
                        "  list.innerHTML = tasks.map((t,i) => `<li><span>${t}</span><button onclick=\"del(${i})\">Done</button></li>`).join('');\n" +
                        "}\n" +
                        "window.del = i => { tasks.splice(i,1); render(); };\n" +
                        "document.getElementById('addBtn').onclick = () => {\n" +
                        "  const val = document.getElementById('taskInput').value.trim();\n" +
                        "  if (val) { tasks.push(val); document.getElementById('taskInput').value = ''; render(); }\n" +
                        "};\n" +
                        "render();\n");
        list.add(tasks);

        return list;
    }

    public static TemplateItem findById(String id) {
        for (TemplateItem t : getTemplates()) {
            if (t.id.equals(id)) return t;
        }
        return getTemplates().get(0);
    }
}
