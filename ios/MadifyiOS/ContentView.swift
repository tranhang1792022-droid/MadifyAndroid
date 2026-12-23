import SwiftUI
import WebKit

struct WebView: UIViewRepresentable {
    let urlString: String
    @Binding var currentURL: String

    func makeCoordinator() -> Coordinator {
        Coordinator(self)
    }

    func makeUIView(context: Context) -> WKWebView {
        let webView = WKWebView()
        webView.navigationDelegate = context.coordinator
        if let url = URL(string: urlString) {
            webView.load(URLRequest(url: url))
        }
        return webView
    }

    func updateUIView(_ uiView: WKWebView, context: Context) {
        if let url = URL(string: urlString), uiView.url?.absoluteString != urlString {
            uiView.load(URLRequest(url: url))
        }
    }

    class Coordinator: NSObject, WKNavigationDelegate {
        var parent: WebView
        init(_ parent: WebView) { self.parent = parent }

        func webView(_ webView: WKWebView, didFinish navigation: WKNavigation!) {
            if let url = webView.url?.absoluteString {
                parent.currentURL = url
            }
        }

        func webView(_ webView: WKWebView, decidePolicyFor navigationAction: WKNavigationAction, decisionHandler: @escaping (WKNavigationActionPolicy) -> Void) {
            if let urlStr = navigationAction.request.url?.absoluteString.lowercased() {
                let blockedKeywords = [
                    "doubleclick.net", "googlesyndication.com", "googleadservices.com",
                    "shopee", "shope.ee", "shp.ee", "tiktokshop", "shop.tiktok", "vt.tiktok.com", "vm.tiktok.com",
                    "kubet", "jun88", "hi88", "new88", "789bet", "shbet", "f8bet", "mb66", "okvip", "8xbet",
                    "sunwin", "go88", "hitclub", "b52", "rikvip", "taixiu", "tai-xiu", "xocdia", "nhacai",
                    "ca-cuoc", "cacuoc", "casino", "bet88", "188bet", "w88", "m88", "fb88", "fun88", "bk8", "vn88", "lode", "nohu"
                ]
                if blockedKeywords.contains(where: { urlStr.contains($0) }) {
                    decisionHandler(.cancel)
                    return
                }
            }
            decisionHandler(.allow)
        }
    }
}

struct ContentView: View {
    @State private var inputURL = "https://duckduckgo.com"
    @State private var activeURL = "https://duckduckgo.com"

    var body: some View {
        VStack(spacing: 0) {
            HStack {
                TextField("Search or enter URL...", text: $inputURL)
                    .textFieldStyle(.roundedBorder)
                    .autocapitalization(.none)
                    .disableAutocorrection(true)
                    .onSubmit { loadInput() }
                Button("Go") { loadInput() }
            }
            .padding(8)
            .background(Color(UIColor.secondarySystemBackground))

            WebView(urlString: activeURL, currentURL: $inputURL)
        }
    }

    private func loadInput() {
        let trimmed = inputURL.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.hasPrefix("http://") || trimmed.hasPrefix("https://") {
            activeURL = trimmed
        } else if trimmed.contains(".") && !trimmed.contains(" ") {
            activeURL = "https://\(trimmed)"
        } else {
            let encoded = trimmed.addingPercentEncoding(withAllowedCharacters: .urlQueryAllowed) ?? trimmed
            activeURL = "https://duckduckgo.com/?q=\(encoded)"
        }
    }
}
