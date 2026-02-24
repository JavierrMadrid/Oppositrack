---
name: android-kotlin-development
description: Develop native Android apps with Kotlin. Covers MVVM with Jetpack, Compose for modern UI, Retrofit for API calls, Room for local storage, navigation architecture, and comprehensive mobile UX best practices based on Material Design 3, Nielsen's heuristics, WCAG accessibility standards, and modern interaction design principles.
---

# Android Kotlin Development

## Overview

Build robust native Android applications using Kotlin with modern architecture patterns, Jetpack libraries, Compose for declarative UI, and **industry-standard mobile UX best practices** that ensure usable, accessible, and delightful user experiences.

## When to Use

- Creating native Android applications with best practices
- Using Kotlin for type-safe development
- Implementing MVVM architecture with Jetpack
- Building modern UIs with Jetpack Compose
- Integrating with Android platform APIs
- Designing mobile interfaces with proper UX patterns

## Instructions

### 1. **Models & API Service**

```kotlin
// Models
data class User(
  val id: String,
  val name: String,
  val email: String,
  val avatarUrl: String? = null
)

data class Item(
  val id: String,
  val title: String,
  val description: String,
  val imageUrl: String? = null,
  val price: Double
)

// API Service with Retrofit
interface ApiService {
  @GET("/users/{id}")
  suspend fun getUser(@Path("id") userId: String): User

  @PUT("/users/{id}")
  suspend fun updateUser(
    @Path("id") userId: String,
    @Body user: User
  ): User

  @GET("/items")
  suspend fun getItems(@Query("filter") filter: String = "all"): List<Item>

  @POST("/items")
  suspend fun createItem(@Body item: Item): Item
}

// Network client setup
@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {
  @Provides
  @Singleton
  fun provideRetrofit(): Retrofit {
    val httpClient = OkHttpClient.Builder()
      .addInterceptor { chain ->
        val original = chain.request()
        val requestBuilder = original.newBuilder()

        val token = PreferencesManager.getToken()
        if (token.isNotEmpty()) {
          requestBuilder.addHeader("Authorization", "Bearer $token")
        }

        requestBuilder.addHeader("Content-Type", "application/json")
        chain.proceed(requestBuilder.build())
      }
      .connectTimeout(30, TimeUnit.SECONDS)
      .readTimeout(30, TimeUnit.SECONDS)
      .build()

    return Retrofit.Builder()
      .baseUrl("https://api.example.com")
      .client(httpClient)
      .addConverterFactory(GsonConverterFactory.create())
      .build()
  }

  @Provides
  @Singleton
  fun provideApiService(retrofit: Retrofit): ApiService {
    return retrofit.create(ApiService::class.java)
  }
}
```

### 2. **MVVM ViewModels with Jetpack**

```kotlin
@HiltViewModel
class UserViewModel @Inject constructor(
  private val apiService: ApiService
) : ViewModel() {
  private val _user = MutableStateFlow<User?>(null)
  val user: StateFlow<User?> = _user.asStateFlow()

  private val _isLoading = MutableStateFlow(false)
  val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

  private val _errorMessage = MutableStateFlow<String?>(null)
  val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

  fun fetchUser(userId: String) {
    viewModelScope.launch {
      _isLoading.value = true
      _errorMessage.value = null

      try {
        val user = apiService.getUser(userId)
        _user.value = user
      } catch (e: Exception) {
        _errorMessage.value = e.message ?: "Unknown error"
      } finally {
        _isLoading.value = false
      }
    }
  }

  fun logout() {
    _user.value = null
  }
}

@HiltViewModel
class ItemsViewModel @Inject constructor(
  private val apiService: ApiService
) : ViewModel() {
  private val _items = MutableStateFlow<List<Item>>(emptyList())
  val items: StateFlow<List<Item>> = _items.asStateFlow()

  private val _isLoading = MutableStateFlow(false)
  val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

  fun fetchItems(filter: String = "all") {
    viewModelScope.launch {
      _isLoading.value = true
      try {
        val items = apiService.getItems(filter)
        _items.value = items
      } catch (e: Exception) {
        println("Error fetching items: ${e.message}")
      } finally {
        _isLoading.value = false
      }
    }
  }

  fun addItem(item: Item) {
    viewModelScope.launch {
      try {
        val created = apiService.createItem(item)
        _items.value = _items.value + created
      } catch (e: Exception) {
        println("Error creating item: ${e.message}")
      }
    }
  }
}
```

### 3. **Jetpack Compose UI**

```kotlin
@Composable
fun MainScreen() {
  val navController = rememberNavController()

  NavHost(navController = navController, startDestination = "home") {
    composable("home") { HomeScreen(navController) }
    composable("profile") { ProfileScreen(navController) }
    composable("details/{itemId}") { backStackEntry ->
      val itemId = backStackEntry.arguments?.getString("itemId") ?: return@composable
      DetailsScreen(itemId = itemId, navController = navController)
    }
  }
}

@Composable
fun HomeScreen(navController: NavController) {
  val viewModel: ItemsViewModel = hiltViewModel()
  val items by viewModel.items.collectAsState()
  val isLoading by viewModel.isLoading.collectAsState()

  LaunchedEffect(Unit) {
    viewModel.fetchItems()
  }

  Scaffold(
    topBar = { TopAppBar(title = { Text("Items") }) }
  ) { paddingValues ->
    if (isLoading) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
    } else {
      LazyColumn(
        modifier = Modifier
          .padding(paddingValues)
          .fillMaxSize(),
        contentPadding = PaddingValues(8.dp)
      ) {
        items(items) { item ->
          ItemCard(
            item = item,
            onClick = { navController.navigate("details/${item.id}") }
          )
        }
      }
    }
  }
}

@Composable
fun ItemCard(item: Item, onClick: () -> Unit) {
  Card(
    modifier = Modifier
      .fillMaxWidth()
      .padding(8.dp)
      .clickable { onClick() }
  ) {
    Row(modifier = Modifier.padding(16.dp)) {
      Column(modifier = Modifier.weight(1f)) {
        Text(text = item.title, style = MaterialTheme.typography.headlineSmall)
        Text(text = item.description, style = MaterialTheme.typography.bodyMedium)
        Text(text = "$${item.price}", style = MaterialTheme.typography.bodySmall)
      }
      Icon(imageVector = Icons.Default.ArrowForward, contentDescription = null)
    }
  }
}

@Composable
fun ProfileScreen(navController: NavController) {
  val viewModel: UserViewModel = hiltViewModel()
  val user by viewModel.user.collectAsState()
  val isLoading by viewModel.isLoading.collectAsState()

  LaunchedEffect(Unit) {
    viewModel.fetchUser("current-user")
  }

  Scaffold(
    topBar = { TopAppBar(title = { Text("Profile") }) }
  ) { paddingValues ->
    if (isLoading) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
      }
    } else if (user != null) {
      Column(
        modifier = Modifier
          .padding(paddingValues)
          .fillMaxSize()
          .padding(16.dp)
      ) {
        Text(text = user!!.name, style = MaterialTheme.typography.headlineMedium)
        Text(text = user!!.email, style = MaterialTheme.typography.bodyMedium)

        Spacer(modifier = Modifier.height(24.dp))

        Button(
          onClick = { viewModel.logout() },
          modifier = Modifier.fillMaxWidth()
        ) {
          Text("Logout")
        }
      }
    }
  }
}

@Composable
fun DetailsScreen(itemId: String, navController: NavController) {
  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text("Details") },
        navigationIcon = {
          IconButton(onClick = { navController.popBackStack() }) {
            Icon(Icons.Default.ArrowBack, contentDescription = "Back")
          }
        }
      )
    }
  ) { paddingValues ->
    Column(
      modifier = Modifier
        .padding(paddingValues)
        .fillMaxSize()
        .padding(16.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.Center
    ) {
      Text("Item ID: $itemId", style = MaterialTheme.typography.headlineSmall)
    }
  }
}
```

---

## 4. Mobile UX Best Practices & Standards

This section integrates the most important UX principles, rules, and standards for mobile app development, based on recognized industry experts and frameworks: **Jakob Nielsen's 10 Usability Heuristics**, **Google Material Design 3**, **Apple Human Interface Guidelines**, **WCAG Accessibility Standards**, and insights from the **Nielsen Norman Group**, **Baymard Institute**, and current mobile UX research.

---

### 4.1 Foundational UX Principles (Nielsen's 10 Heuristics Applied to Mobile)

Apply these universally accepted usability heuristics in every screen and interaction:

1. **Visibility of System Status** — Always inform the user about what is happening. Show loading indicators, progress bars, sync status, and confirmation feedback. Never leave the user wondering if their action registered.
2. **Match Between System and Real World** — Use language, icons, and concepts familiar to the user. Avoid technical jargon. Follow real-world conventions and natural information ordering.
3. **User Control and Freedom** — Provide clear "emergency exits" (back buttons, undo, cancel). Support swipe-to-go-back gestures. Never trap users in a flow without escape.
4. **Consistency and Standards** — Follow platform conventions (Material Design on Android, HIG on iOS). Use consistent terminology, icons, and interaction patterns throughout the app. Users should not have to wonder whether different words, situations, or actions mean the same thing.
5. **Error Prevention** — Design to prevent errors before they happen. Use input validation, confirmation dialogs for destructive actions, smart defaults, and constrained inputs (date pickers instead of free text).
6. **Recognition Rather Than Recall** — Minimize the user's memory load. Make options, actions, and information visible. Show recent searches, prefill forms, and use contextual menus.
7. **Flexibility and Efficiency of Use** — Support both novice and expert users. Provide shortcuts, gesture-based actions, and allow customization. Let experienced users accelerate frequent tasks.
8. **Aesthetic and Minimalist Design** — Every element on screen should serve a purpose. Remove visual clutter. Prioritize content over chrome. Each additional piece of information competes with the relevant information and diminishes its visibility.
9. **Help Users Recognize, Diagnose, and Recover from Errors** — Error messages must be in plain language, precisely indicate the problem, and constructively suggest a solution. Never show raw error codes to the user.
10. **Help and Documentation** — Provide contextual help, tooltips, and onboarding flows. Documentation should be easy to search and focused on the user's current task.

---

### 4.2 Touch Interaction & Targets

Touch is the primary input on mobile. Poor touch targets are the #1 cause of frustration.

- **Minimum touch target size: 48x48 dp** (Material Design 3 standard). Apple recommends 44x44 pt. The average fingertip is 1.6–2 cm wide; targets smaller than ~1 cm cause significant error rates.
- **Minimum spacing between touch targets: 8 dp** to prevent accidental taps on adjacent elements.
- **Place primary actions in the thumb zone** — the bottom-center area of the screen. The most reachable zone on a phone held with one hand is the lower-center portion. Place critical CTAs (Call-To-Action) and navigation here.
- **Provide haptic and visual feedback** for every touch interaction. Buttons should respond with ripple effects, color changes, or subtle animations to confirm the tap was registered.
- **Support standard gestures** consistently: swipe to go back, pull to refresh, long press for contextual options, pinch to zoom on images/maps. Do not override system gestures.
- **Avoid gesture-only actions** without visible affordances — every gesture should have a discoverable alternative (button, menu item).

```kotlin
// ✅ GOOD: Proper touch target sizing in Compose
IconButton(
    onClick = { /* action */ },
    modifier = Modifier.size(48.dp) // Meets Material 3 minimum
) {
    Icon(Icons.Default.Favorite, contentDescription = "Add to favorites")
}

// ❌ BAD: Touch target too small
Icon(
    Icons.Default.Favorite,
    contentDescription = "Add to favorites",
    modifier = Modifier
        .size(16.dp) // Way too small for touch
        .clickable { /* action */ }
)
```

---

### 4.3 Navigation & Information Architecture

- **Use familiar navigation patterns**: Bottom Navigation Bar (3–5 top-level destinations), Navigation Drawer for secondary sections, Tabs for peer content. Do not invent novel navigation paradigms.
- **Flat hierarchy preferred**: Minimize depth. Users should reach any primary content in ≤ 3 taps from the home screen.
- **Always show a clear "back" affordance** — either the system back gesture or an explicit back arrow in the top bar.
- **Persist navigation state** across configuration changes and process death using `rememberSaveable` and `SavedStateHandle`.
- **Indicate current location** clearly — highlight the active tab/item in bottom navigation, show breadcrumbs or contextual titles.
- **Avoid "dead ends"**: Every screen should offer a path forward or back. Empty states should include a clear CTA (e.g., "Add your first item").
- **Deep linking support**: Enable navigation to specific content via URIs for notifications, sharing, and external entry points.

```kotlin
// ✅ GOOD: Bottom navigation with clear active state
NavigationBar {
    items.forEachIndexed { index, item ->
        NavigationBarItem(
            icon = { Icon(item.icon, contentDescription = item.label) },
            label = { Text(item.label) },
            selected = currentRoute == item.route,
            onClick = {
                navController.navigate(item.route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        )
    }
}
```

---

### 4.4 Visual Design & Layout

#### Typography & Readability
- **Minimum body text size: 14sp–16sp**. Anything below 12sp is effectively unreadable on mobile.
- **Use Material 3 type scale** consistently: `displayLarge` → `labelSmall`. Do not create custom text styles unless strictly necessary.
- **Line length**: Aim for 30–40 characters per line on mobile for optimal readability.
- **Sufficient line height**: 1.4–1.6× the font size for body text.
- **Limit font families to 2 maximum** (one for headings, one for body).

#### Color & Contrast
- **Follow WCAG 2.1 AA minimum**: Contrast ratio of **4.5:1 for normal text**, **3:1 for large text** (18sp+ or 14sp+ bold).
- **Use Material 3 dynamic color** where appropriate, but always validate contrast programmatically.
- **Never rely on color alone** to convey information (color blindness affects ~8% of men). Combine color with icons, labels, or patterns.
- **Support dark theme** — it reduces eye strain in low light, saves battery on OLED, and is expected by modern users.

```kotlin
// ✅ GOOD: Material 3 theme with dark support
@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context)
            else dynamicLightColorScheme(context)
        }
        darkTheme -> darkColorScheme()
        else -> lightColorScheme()
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
```

#### Spacing & Layout
- **Use 8dp grid system** (Material Design standard) for all margins, padding, and spacing.
- **Consistent padding**: 16dp horizontal padding for screen content is the standard baseline.
- **Whitespace is a feature**, not wasted space. It improves scanability and reduces cognitive load.
- **One primary action per screen** — if a screen tries to do too much, split it into multiple steps.

---

### 4.5 Loading, Performance & Perceived Speed

Users expect apps to feel instant. Perceived performance matters as much as actual performance.

- **Show skeleton screens** instead of blank screens or spinners when loading content. Skeleton loaders give users a sense of structure and feel faster.
- **Optimistic UI updates**: Update the UI immediately on user action and reconcile with the server in the background (e.g., toggling a favorite).
- **Loading indicator thresholds**: Show a spinner only if loading takes > 300ms. For < 1s, use a subtle indicator. For > 2s, add a text hint explaining the wait.
- **Lazy loading / pagination** for lists: Use `LazyColumn` with paging via Jetpack Paging 3 library. Never load an entire dataset into memory.
- **Cache aggressively**: Use Room for offline-first data, Coil/Glide with disk cache for images.
- **Target cold start < 2 seconds** and navigation transitions < 300ms.

```kotlin
// ✅ GOOD: Skeleton loading pattern
@Composable
fun ItemCardSkeleton() {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(8.dp)
    ) {
        Row(modifier = Modifier.padding(16.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.6f)
                        .height(20.dp)
                        .background(
                            MaterialTheme.colorScheme.surfaceVariant,
                            RoundedCornerShape(4.dp)
                        )
                )
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .height(14.dp)
                        .background(
                            MaterialTheme.colorScheme.surfaceVariant,
                            RoundedCornerShape(4.dp)
                        )
                )
            }
        }
    }
}
```

---

### 4.6 Accessibility (a11y)

Accessibility is not optional. It is a legal requirement in many jurisdictions and a moral obligation.

#### Mandatory Standards (WCAG 2.1 Level AA)
- **All images must have `contentDescription`**. Use `null` only for purely decorative elements.
- **All interactive elements must be navigable via TalkBack** (Android screen reader). Test every screen with TalkBack enabled.
- **Minimum text contrast ratio: 4.5:1** (normal text) / **3:1** (large text).
- **Touch targets: minimum 48x48 dp** (see section 4.2).
- **Support font scaling**: Use `sp` units for text. Test the app at 200% font scale — layouts must not break.
- **Respect system accessibility settings**: Reduced motion, high contrast, font size, display size.

#### Compose-Specific Accessibility
```kotlin
// ✅ GOOD: Semantic descriptions for screen readers
Icon(
    Icons.Default.ShoppingCart,
    contentDescription = "Shopping cart, 3 items" // Descriptive, contextual
)

// ✅ GOOD: Merge semantics for compound elements
Row(
    modifier = Modifier.semantics(mergeDescendants = true) { }
) {
    Text("Price:")
    Text("$29.99")
    // TalkBack reads: "Price: $29.99" as a single unit
}

// ✅ GOOD: Custom actions for complex interactions
Box(
    modifier = Modifier.semantics {
        stateDescription = if (isExpanded) "Expanded" else "Collapsed"
        customActions = listOf(
            CustomAccessibilityAction("Toggle details") {
                onToggle()
                true
            }
        )
    }
)

// ✅ GOOD: Heading semantics for screen structure
Text(
    text = "Settings",
    modifier = Modifier.semantics { heading() },
    style = MaterialTheme.typography.headlineMedium
)
```

#### Accessibility Checklist
- [ ] All images have meaningful `contentDescription` or `null` for decorative
- [ ] Touch targets ≥ 48x48 dp
- [ ] Color contrast meets WCAG AA (4.5:1 text, 3:1 large text)
- [ ] App is fully navigable with TalkBack
- [ ] Text scales properly up to 200%
- [ ] Focus order is logical and predictable
- [ ] No information conveyed by color alone
- [ ] Animations respect `prefers-reduced-motion`
- [ ] Error messages are announced to screen readers
- [ ] Forms have proper labels associated with inputs

---

### 4.7 Forms & Input

Forms are where most user frustration occurs on mobile. Minimize friction at all costs.

- **Minimize form fields**: Every extra field reduces conversion. Ask only for what is strictly necessary.
- **Use appropriate keyboard types**: `KeyboardType.Email`, `.Phone`, `.Number`, `.Password`. This alone dramatically improves input speed.
- **Show/hide password toggle** on all password fields.
- **Real-time inline validation** — validate as the user types or on focus loss, not only on submit. Show errors next to the field, not at the top of the page.
- **Smart defaults and autofill**: Pre-populate known data. Support Android Autofill framework.
- **Use constrained inputs over free text** when possible: date pickers, dropdowns, radio buttons, sliders.
- **Mark optional fields**, not required ones (most fields should be required; marking optional is clearer).
- **Clear error states** with specific, actionable messages: "Email must include @" not "Invalid input."

```kotlin
// ✅ GOOD: Proper input field with keyboard type, validation, and error state
@Composable
fun EmailField(
    email: String,
    onEmailChange: (String) -> Unit,
    isError: Boolean,
    errorMessage: String?
) {
    OutlinedTextField(
        value = email,
        onValueChange = onEmailChange,
        label = { Text("Email address") },
        placeholder = { Text("you@example.com") },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Email,
            imeAction = ImeAction.Next
        ),
        isError = isError,
        supportingText = if (isError && errorMessage != null) {
            { Text(errorMessage, color = MaterialTheme.colorScheme.error) }
        } else null,
        singleLine = true,
        modifier = Modifier.fillMaxWidth()
    )
}
```

---

### 4.8 Feedback, Microinteractions & Motion

Feedback is how the app communicates with the user. Silence breeds confusion.

- **Every user action must produce visible feedback** within 100ms — ripple effect, color change, animation, haptic vibration.
- **Use Snackbars for non-critical confirmations** ("Item added to cart") and Dialogs for critical decisions ("Delete your account?").
- **Animations should be purposeful**, not decorative. Duration: 200–500ms is the optimal range for UI transitions (per research by Google's Motion Design team). Anything < 100ms is invisible; > 1s feels sluggish.
- **Use `AnimatedVisibility`, `animateContentSize`, and `Crossfade`** for smooth state transitions in Compose.
- **Respect `Settings.Global.ANIMATOR_DURATION_SCALE`** — if the user has disabled animations, skip them.
- **Success/error states should be visually distinct**: Use color, icons, and text together (not color alone).

```kotlin
// ✅ GOOD: Animated content transition
AnimatedVisibility(
    visible = isVisible,
    enter = fadeIn(animationSpec = tween(300)) +
            slideInVertically(initialOffsetY = { it / 4 }),
    exit = fadeOut(animationSpec = tween(200))
) {
    ContentCard()
}

// ✅ GOOD: Snackbar for non-blocking feedback
val snackbarHostState = remember { SnackbarHostState() }
LaunchedEffect(successMessage) {
    successMessage?.let {
        snackbarHostState.showSnackbar(
            message = it,
            actionLabel = "Undo",
            duration = SnackbarDuration.Short
        )
    }
}
```

---

### 4.9 Onboarding & Empty States

The first experience determines whether a user keeps or deletes the app. 75% of apps are opened only once after download.

- **Progressive onboarding** over upfront tutorials. Show features in context, when the user first encounters them.
- **Limit onboarding to 3 screens maximum** if using a walkthrough carousel.
- **Allow skipping onboarding** — always provide a "Skip" action.
- **Delay account creation** as long as possible. Let users explore value before asking them to sign up.
- **Empty states must be helpful**, not just decorative. Include: illustration/icon + explanatory text + primary CTA. Example: "No items yet. Tap + to add your first item."
- **Pre-populate with sample data** or suggestions when possible to show the app's potential.

```kotlin
// ✅ GOOD: Helpful empty state
@Composable
fun EmptyState(
    icon: ImageVector,
    title: String,
    description: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null, // Decorative
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(onClick = onAction) {
            Text(actionLabel)
        }
    }
}
```

---

### 4.10 Offline & Error Handling UX

Mobile users frequently lose connectivity. The app must handle this gracefully.

- **Offline-first architecture**: Cache data locally with Room. Show cached data even without connection.
- **Show connectivity status** unobtrusively (e.g., a top banner: "You're offline. Changes will sync when reconnected").
- **Queue user actions** when offline and sync when connection returns. Inform the user of pending changes.
- **Error screens must offer recovery** — "Retry" button, "Go back", or alternative paths. Never show a dead end.
- **Differentiate error types visually**: Network errors vs. server errors vs. client validation errors.
- **Provide an offline mode experience**: Allow browsing cached content, drafting content, or playing cached media.

---

### 4.11 UX Writing & Microcopy

Words in the interface are part of the UX. Follow Material Design's communication principles.

- **Be concise**: Button labels should be 1–3 words. Titles ≤ 5 words.
- **Be specific**: "Save photo" instead of "OK". "Delete conversation" instead of "Delete."
- **Use active voice**: "You saved the file" not "The file has been saved."
- **Positive framing**: "Keep editing" instead of "Discard changes?". Frame actions by what they achieve.
- **Avoid technical jargon**: "Something went wrong" not "Error 500: Internal Server Exception."
- **Write for scanning**: Users don't read on mobile, they scan. Front-load the most important word in labels and messages.
- **Consistent terminology**: If you call it "Cart" in one place, don't call it "Basket" in another.

---

### 4.12 Platform Compliance

- **Follow Material Design 3 guidelines** for Android. Do not port iOS patterns (HIG) to Android or vice versa. Each platform has its own navigation paradigms, icon styles, and interaction patterns.
- **Use standard Android components** (`NavigationBar`, `TopAppBar`, `FloatingActionButton`, `BottomSheet`) instead of custom implementations when possible.
- **Support predictive back gesture** (Android 14+).
- **Support edge-to-edge display** with proper inset handling.
- **Adapt for different screen sizes**: Use `WindowSizeClass` to support phones, foldables, and tablets with responsive layouts.
- **Support landscape orientation** or explicitly lock to portrait — but test both.

```kotlin
// ✅ GOOD: Responsive layout with WindowSizeClass
@Composable
fun AdaptiveLayout(windowSizeClass: WindowSizeClass) {
    when (windowSizeClass.widthSizeClass) {
        WindowWidthSizeClass.Compact -> {
            // Phone: Single-pane layout with bottom navigation
            PhoneLayout()
        }
        WindowWidthSizeClass.Medium -> {
            // Foldable/small tablet: Navigation rail + content
            MediumLayout()
        }
        WindowWidthSizeClass.Expanded -> {
            // Large tablet: List-detail side by side
            ExpandedLayout()
        }
    }
}
```

---

## Best Practices

### ✅ DO — Architecture & Code
- Use Kotlin for all new Android code
- Implement MVVM with Jetpack libraries
- Use Jetpack Compose for UI development
- Leverage coroutines for async operations
- Use Room for local data persistence
- Implement proper error handling
- Use Hilt for dependency injection
- Use StateFlow for reactive state
- Test on multiple device types
- Follow Android design guidelines

### ✅ DO — UX & Design
- Follow Material Design 3 guidelines and platform conventions
- Apply Nielsen's 10 usability heuristics as a design checklist
- Ensure touch targets are ≥ 48x48 dp with ≥ 8dp spacing
- Meet WCAG 2.1 AA contrast minimums (4.5:1 text, 3:1 large)
- Test every screen with TalkBack and at 200% font scale
- Use skeleton loaders instead of blank screens
- Design helpful empty states with clear CTAs
- Support dark theme and dynamic color
- Handle offline scenarios gracefully with cached data
- Provide immediate visual/haptic feedback for every interaction
- Use progressive onboarding, not upfront tutorials
- Write concise, specific, jargon-free microcopy
- Support edge-to-edge, predictive back, and responsive layouts
- Use constrained inputs and smart defaults in forms
- Validate inline in real time, not only on submit

### ❌ DON'T — Architecture & Code
- Store tokens in SharedPreferences
- Make network calls on main thread
- Ignore lifecycle management
- Skip null safety checks
- Hardcode strings and resources
- Ignore configuration changes
- Store passwords in code
- Deploy without device testing
- Use deprecated APIs
- Accumulate memory leaks

### ❌ DON'T — UX & Design
- Make touch targets smaller than 48x48 dp
- Use color alone to convey meaning or state
- Show raw error codes or technical messages to users
- Create custom navigation patterns when standard ones exist
- Show spinner/loading for micro-interactions (< 300ms)
- Require account creation before showing app value
- Use animations > 500ms for UI transitions
- Override system back gesture behavior
- Ignore font scaling and system accessibility settings
- Leave empty states blank without guidance
- Show "dead end" error screens without recovery actions
- Port iOS design patterns to Android (or vice versa)
- Clutter screens with too many actions or information
- Use inconsistent terminology across the app
- Block main thread with synchronous I/O or heavy computation

---

## References & Further Reading

- [Material Design 3 Guidelines](https://m3.material.io/)
- [Jakob Nielsen's 10 Usability Heuristics](https://www.nngroup.com/articles/ten-usability-heuristics/)
- [WCAG 2.1 Guidelines](https://www.w3.org/TR/WCAG21/)
- [Android Accessibility Guide](https://developer.android.com/guide/topics/ui/accessibility)
- [Compose Accessibility](https://developer.android.com/jetpack/compose/accessibility)
- [Android Large Screen Guidelines](https://developer.android.com/guide/topics/large-screens/overview)
- [Baymard Institute Mobile UX Research](https://baymard.com/blog/mobile-ux-ecommerce)
- [Peter Morville's UX Honeycomb](https://semanticstudios.com/user_experience_design/)
- [Don Norman — The Design of Everyday Things](https://www.nngroup.com/books/design-everyday-things-revised/)
