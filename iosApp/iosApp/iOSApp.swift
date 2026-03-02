import SwiftUI
import ComposeApp  // KMP shared module

@main
struct iOSApp: App {

    var body: some Scene {
        WindowGroup {
            ContentView()
                .onOpenURL { url in
                    // Interceptar el deep link oppositrack:// y pasarlo a Supabase Auth
                    // El SDK de supabase-kt expone handleDeeplink via SupabaseClientProvider
                    guard url.scheme == "oppositrack" else { return }
                    SupabaseClientProviderKt.handleDeepLink(url: url.absoluteString)
                }
        }
    }
}