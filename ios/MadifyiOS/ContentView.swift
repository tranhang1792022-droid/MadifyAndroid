import SwiftUI
import WebKit

struct BrowserTab: Identifiable, Codable {
    var id = UUID()
    var title: String = "Google"
    var url: String = "https://www.google.com"
}

enum WebNavAction {
    case back, forward, reload
}

struct WebView: UIViewRepresentable {
    let urlString: String
    @Binding var currentURL: String
    @Binding var pageTitle: String
    @Binding var blockedCount: Int
    @Binding var navAction: WebNavAction?
    let adblockEnabled: Bool

    func makeCoordinator() -> Coordinator {
        Coordinator(self)
    }

    func makeUIView(context: Context) -> WKWebView {
        let webView = WKWebView()
        webView.navigationDelegate = context.coordinator
        webView.allowsBackForwardNavigationGestures = true
        context.coordinator.lastLoadedURL = urlString
        if let url = URL(string: urlString) {
            webView.load(URLRequest(url: url))
        }
        return webView
    }

    func updateUIView(_ uiView: WKWebView, context: Context) {
        if let action = navAction {
            DispatchQueue.main.async { navAction = nil }
            switch action {
            case .back: if uiView.canGoBack { uiView.goBack() }
            case .forward: if uiView.canGoForward { uiView.goForward() }
            case .reload: uiView.reload()
            }
            return
        }
        if urlString != context.coordinator.lastLoadedURL, let url = URL(string: urlString) {
            context.coordinator.lastLoadedURL = urlString
            uiView.load(URLRequest(url: url))
        }
    }

    class Coordinator: NSObject, WKNavigationDelegate {
        var parent: WebView
        var lastLoadedURL: String = ""
        init(_ parent: WebView) { self.parent = parent }

        func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) {
            if let url = webView.url?.absoluteString {
                lastLoadedURL = url
                parent.currentURL = url
            }
            if let title = webView.title, !title.isEmpty {
                parent.pageTitle = title
            }
        }

        func webView(_ webView: WKWebView, decidePolicyFor navigationAction: WKNavigationAction, decisionHandler: @escaping (WKNavigationActionPolicy) -> Void) {
            if parent.adblockEnabled,
               navigationAction.navigationType == .linkActivated || navigationAction.targetFrame == nil,
               let urlStr = navigationAction.request.url?.absoluteString.lowercased() {
                let blockedKeywords = [
                    "doubleclick.net", "googlesyndication.com", "googleadservices.com",
                    "shopee", "shope.ee", "shp.ee", "tiktokshop", "shop.tiktok", "vt.tiktok.com", "vm.tiktok.com",
                    "kubet", "jun88", "hi88", "new88", "789bet", "shbet", "f8bet", "mb66", "okvip", "8xbet",
                    "sunwin", "go88", "hitclub", "b52", "rikvip", "taixiu", "tai-xiu", "xocdia", "nhacai",
                    "ca-cuoc", "cacuoc", "casino", "bet88", "188bet", "w88", "m88", "fb88", "fun88", "bk8", "vn88", "lode", "nohu"
                ]
                if blockedKeywords.contains(where: { urlStr.contains($0) }) {
                    parent.blockedCount += 1
                    decisionHandler(.cancel)
                    return
                }
            }
            decisionHandler(.allow)
        }
    }
}

struct ContentView: View {
    @State private var tabs: [BrowserTab] = [BrowserTab()]
    @State private var activeTabIndex: Int = 0
    @State private var inputURL: String = "https://www.google.com"
    @State private var showSettings: Bool = false
    @State private var showTabGrid: Bool = false
    @State private var tabSearchText: String = ""
    @State private var navAction: WebNavAction? = nil

    @State private var adblockEnabled: Bool = true
    @State private var blockedCount: Int = 0
    @State private var emberMinutes: Double = 15
    @State private var memoryLimitMb: Double = 512
    @State private var dnsIndex: Int = 1
    @State private var themeIndex: Int = 0

    private let dnsProviders = ["System", "Cloudflare", "AdGuard", "Quad9", "Google"]
    private let themeNames = ["Volcano Dark", "Soft Light", "Ocean Blue", "Neon Purple", "Forest Green"]
    private let themeAccents: [Color] = [.orange, .pink, .cyan, .purple, .green]

    var body: some View {
        VStack(spacing: 0) {
            // Top bar
            HStack(spacing: 8) {
                TextField("Search Google or enter URL...", text: $inputURL)
                    .textFieldStyle(.roundedBorder)
                    .autocapitalization(.none)
                    .disableAutocorrection(true)
                    .onSubmit { loadInput() }

                Button(action: loadInput) {
                    Image(systemName: "magnifyingglass")
                        .font(.title3)
                        .foregroundColor(.orange)
                }

                Button(action: { navAction = .reload }) {
                    Image(systemName: "arrow.clockwise")
                        .font(.title3)
                        .foregroundColor(.orange)
                }

                Button(action: addNewTab) {
                    Image(systemName: "plus")
                        .font(.title3)
                        .foregroundColor(.orange)
                }
            }
            .padding(8)
            .background(Color(UIColor.secondarySystemBackground))

            // Tab strip
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 6) {
                    ForEach(Array(tabs.enumerated()), id: \.element.id) { idx, tab in
                        HStack(spacing: 6) {
                            Text(tab.title.prefix(14))
                                .font(.caption)
                                .lineLimit(1)
                            if tabs.count > 1 {
                                Button(action: { closeTab(at: idx) }) {
                                    Image(systemName: "xmark")
                                        .font(.caption2)
                                }
                            }
                        }
                        .padding(.horizontal, 10)
                        .padding(.vertical, 6)
                        .background(idx == activeTabIndex ? Color.orange : Color(UIColor.tertiarySystemBackground))
                        .foregroundColor(idx == activeTabIndex ? .white : .primary)
                        .cornerRadius(8)
                        .onTapGesture {
                            activeTabIndex = idx
                            inputURL = tabs[idx].url
                        }
                    }
                }
                .padding(.horizontal, 8)
                .padding(.vertical, 6)
            }
            .background(Color(UIColor.systemGroupedBackground))

            // Active WebView
            if tabs.indices.contains(activeTabIndex) {
                WebView(
                    urlString: tabs[activeTabIndex].url,
                    currentURL: Binding(
                        get: { tabs[activeTabIndex].url },
                        set: { newVal in
                            tabs[activeTabIndex].url = newVal
                            inputURL = newVal
                        }
                    ),
                    pageTitle: Binding(
                        get: { tabs[activeTabIndex].title },
                        set: { tabs[activeTabIndex].title = $0 }
                    ),
                    blockedCount: $blockedCount,
                    navAction: $navAction,
                    adblockEnabled: adblockEnabled
                )
                .id(tabs[activeTabIndex].id)
            }

            // Bottom navigation bar (<, >, Home, [N], Menu)
            HStack {
                Button(action: { navAction = .back }) {
                    Image(systemName: "chevron.left")
                        .font(.title3)
                        .frame(maxWidth: .infinity)
                }
                Button(action: { navAction = .forward }) {
                    Image(systemName: "chevron.right")
                        .font(.title3)
                        .frame(maxWidth: .infinity)
                }
                Button(action: {
                    if tabs.indices.contains(activeTabIndex) {
                        tabs[activeTabIndex].url = "https://www.google.com"
                        inputURL = "https://www.google.com"
                    }
                }) {
                    Image(systemName: "house")
                        .font(.title3)
                        .padding(.horizontal, 18)
                        .padding(.vertical, 8)
                        .background(Color(UIColor.tertiarySystemFill))
                        .clipShape(Capsule())
                }
                .frame(maxWidth: .infinity)
                Button(action: { showTabGrid = true }) {
                    Text("\(tabs.count)")
                        .font(.caption.bold())
                        .frame(width: 24, height: 24)
                        .overlay(RoundedRectangle(cornerRadius: 6).stroke(Color.primary, lineWidth: 1.8))
                        .frame(maxWidth: .infinity)
                }
                Button(action: { showSettings = true }) {
                    Image(systemName: "line.3.horizontal")
                        .font(.title3)
                        .frame(maxWidth: .infinity)
                }
            }
            .foregroundColor(.primary)
            .padding(.vertical, 8)
            .background(Color(UIColor.secondarySystemBackground))
        }
        .onAppear { restoreSession() }
        .onChange(of: tabs.map { $0.url }) { _ in saveSession() }
        .onChange(of: activeTabIndex) { _ in saveSession() }
        .sheet(isPresented: $showTabGrid) {
            NavigationView {
                VStack(spacing: 0) {
                    TextField("🔍 Tìm kiếm tab...", text: $tabSearchText)
                        .textFieldStyle(.roundedBorder)
                        .padding(.horizontal)
                        .padding(.top, 8)

                    ScrollView {
                        LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: 12) {
                            ForEach(Array(tabs.enumerated()), id: \.element.id) { idx, tab in
                                if tabSearchText.isEmpty ||
                                    tab.title.localizedCaseInsensitiveContains(tabSearchText) ||
                                    tab.url.localizedCaseInsensitiveContains(tabSearchText) {
                                    VStack(alignment: .leading, spacing: 8) {
                                        HStack {
                                            Text(tab.title.prefix(16))
                                                .font(.subheadline.bold())
                                                .lineLimit(1)
                                            Spacer()
                                            if tabs.count > 1 {
                                                Button(action: { closeTab(at: idx) }) {
                                                    Image(systemName: "xmark.circle.fill")
                                                        .foregroundColor(.secondary)
                                                }
                                            }
                                        }
                                        Text(tab.url)
                                            .font(.caption2)
                                            .foregroundColor(.secondary)
                                            .lineLimit(2)
                                    }
                                    .padding(12)
                                    .frame(maxWidth: .infinity, minHeight: 90, alignment: .topLeading)
                                    .background(idx == activeTabIndex ? Color.green.opacity(0.22) : Color(UIColor.secondarySystemBackground))
                                    .overlay(
                                        RoundedRectangle(cornerRadius: 12)
                                            .stroke(idx == activeTabIndex ? Color.green : Color.clear, lineWidth: 2)
                                    )
                                    .cornerRadius(12)
                                    .onTapGesture {
                                        activeTabIndex = idx
                                        inputURL = tabs[idx].url
                                        showTabGrid = false
                                    }
                                }
                            }
                        }
                        .padding()
                    }
                }
                .navigationTitle("Tabs (\(tabs.count))")
                .toolbar {
                    ToolbarItem(placement: .navigationBarLeading) {
                        Button("＋ Tab mới") {
                            addNewTab()
                            showTabGrid = false
                        }
                    }
                    ToolbarItem(placement: .confirmationAction) {
                        Button("Xong") { showTabGrid = false }
                    }
                }
            }
        }
        .sheet(isPresented: $showSettings) {
            NavigationView {
                Form {
                    Section(header: Text("Shield & Privacy")) {
                        Toggle("Adblock & Popup Shield", isOn: $adblockEnabled)
                        HStack {
                            Text("Blocked Ads / Popups")
                            Spacer()
                            Text("\(blockedCount)").foregroundColor(.orange)
                        }
                    }
                    Section(header: Text("Performance")) {
                        VStack(alignment: .leading) {
                            Text("Ember Tab Timer: \(Int(emberMinutes)) min")
                            Slider(value: $emberMinutes, in: 5...60, step: 5)
                        }
                        VStack(alignment: .leading) {
                            Text("Memory Limit: \(Int(memoryLimitMb)) MB")
                            Slider(value: $memoryLimitMb, in: 128...4096, step: 128)
                        }
                    }
                    Section(header: Text("Network & Theme")) {
                        Picker("Encrypted DNS", selection: $dnsIndex) {
                            ForEach(0..<dnsProviders.count, id: \.self) { i in
                                Text(dnsProviders[i]).tag(i)
                            }
                        }
                        Picker("Theme / Giao diện", selection: $themeIndex) {
                            ForEach(0..<themeNames.count, id: \.self) { i in
                                Text(themeNames[i]).tag(i)
                            }
                        }
                    }
                }
                .navigationTitle("Madify Settings")
                .toolbar {
                    ToolbarItem(placement: .confirmationAction) {
                        Button("Done") { showSettings = false }
                    }
                }
            }
        }
    }

    private func addNewTab() {
        let newTab = BrowserTab(title: "New Tab", url: "https://duckduckgo.com")
        tabs.append(newTab)
        activeTabIndex = tabs.count - 1
        inputURL = newTab.url
    }

    private func closeTab(at index: Int) {
        guard tabs.count > 1 else { return }
        tabs.remove(at: index)
        if activeTabIndex >= tabs.count {
            activeTabIndex = tabs.count - 1
        }
        inputURL = tabs[activeTabIndex].url
    }

    private func loadInput() {
        let trimmed = inputURL.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty, tabs.indices.contains(activeTabIndex) else { return }
        if trimmed.hasPrefix("http://") || trimmed.hasPrefix("https://") {
            tabs[activeTabIndex].url = trimmed
        } else if trimmed.contains(".") && !trimmed.contains(" ") {
            tabs[activeTabIndex].url = "https://\(trimmed)"
        } else {
            let encoded = trimmed.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? trimmed
            tabs[activeTabIndex].url = "https://duckduckgo.com/?q=\(encoded)"
        }
        saveSession()
    }

    private func saveSession() {
        if let data = try? JSONEncoder().encode(tabs) {
            UserDefaults.standard.set(data, forKey: "madify_tabs")
        }
        UserDefaults.standard.set(activeTabIndex, forKey: "madify_active_tab")
        UserDefaults.standard.set(themeIndex, forKey: "madify_theme")
    }

    private func restoreSession() {
        themeIndex = UserDefaults.standard.integer(forKey: "madify_theme")
        if let data = UserDefaults.standard.data(forKey: "madify_tabs"),
           let saved = try? JSONDecoder().decode([BrowserTab].self, from: data),
           !saved.isEmpty {
            tabs = saved
            let savedIdx = UserDefaults.standard.integer(forKey: "madify_active_tab")
            activeTabIndex = min(max(0, savedIdx), tabs.count - 1)
            inputURL = tabs[activeTabIndex].url
        }
    }
}
