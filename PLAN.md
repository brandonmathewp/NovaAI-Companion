Final Design Specification: Android App “Nova AI” (com.nova.ai)

Important Context for the AI

· The existing Android Java project skeleton already contains:
  · google-services.json (Firebase configuration)
  · Firebase BOM 34.11.0 and all other dependencies listed below (already added)
  · Basic project structure with com.nova.ai package, minSdk 26, targetSdk 34
· The AI must not generate Firebase setup or dependency addition code aside from the required dependencies like Auth, Crashlytic, Firestore, etc... Instead, it must generate only the code that implements the features described in this document.

---

1. Overview

· Chat API: Venice AI (/chat/completions), model venice-uncensored
· Image API: Pollinations AI (/v1/images/generations), model zimage, size 1024x1024
· Backend: Firebase Authentication (Email/Password) + Firestore
· Local Storage: No Room. Use SharedPreferences (API keys, image history metadata) and file storage (image files in cache dir, archived branches in external files dir).
· UI: Clean, professional, responsive (weights & gravity). Light/dark/follow system theme.
· Core Features: Streaming chat with Markdown, branching conversations, custom personas, auto‑generation of backstory and message continuation, local image history with reuse, export/import of all user data.

---

2. Firestore Security Rules (to be applied in Firebase Console)

(AI does not generate code for these, but must respect them when writing Firestore queries.)

```
rules_version = '2';
service cloud.firestore {
  match /databases/{database}/documents {
    function isAuthenticated() { return request.auth != null; }
    function isOwnUser(userId) { return request.auth.uid == userId; }
    
    match /users/{userId} {
      allow read, write: if isAuthenticated() && isOwnUser(userId);
      
      match /personas/{personaId} {
        allow read, write: if isAuthenticated() && isOwnUser(userId);
      }
      
      match /conversationBranches/{branchId} {
        allow read, write: if isAuthenticated() && isOwnUser(userId);
        
        match /messages/{messageId} {
          allow read, write: if isAuthenticated() && isOwnUser(userId);
        }
        
        match /summaries/{summaryId} {
          allow read, write: if isAuthenticated() && isOwnUser(userId);
        }
      }
    }
  }
}
```

---

3. Data Models (Java POJOs)

Create the following classes in com.nova.ai.data.model:

3.1 Persona

```java
public class Persona {
    private String id;
    private String name;
    private int age;
    private String gender;
    private String backstory;
    private String responseDirectives;
    private String personality;
    private String appearance;
    private String avatarUrl; // optional, from Firebase Storage
    private long createdAt;
    private long updatedAt;
    // getters/setters
}
```

3.2 ConversationBranch

```java
public class ConversationBranch {
    private String id;
    private String title;
    private String personaId;
    private String parentBranchId; // null for root
    private String branchPointMessageId; // message ID where branch diverged
    private long createdAt;
    private long updatedAt;
    private int tokenCount; // cumulative tokens of all messages in branch
    // getters/setters
}
```

3.3 Message

```java
public class Message {
    private String id;
    private String role; // "user" or "assistant"
    private String content;
    private long timestamp;
    private boolean isEdited;
    private List<EditHistoryEntry> editHistory; // each entry: {content, timestamp}
    private int tokenCount;
    // getters/setters
}

public class EditHistoryEntry {
    private String content;
    private long timestamp;
}
```

3.4 LongTermMemorySummary

```java
public class LongTermMemorySummary {
    private String id;
    private String summaryText;
    private long createdAt;
    private int tokenCountAtSummary;
    private String summarizedMessageStartId;
    private String summarizedMessageEndId;
    // getters/setters
}
```

3.5 ImageHistoryEntry (local only)

```java
public class ImageHistoryEntry {
    private String prompt;
    private String model = "zimage";
    private String size = "1024x1024";
    private int seed;
    private boolean enhance;
    private String localFilePath;
    private long timestamp;
    // getters/setters
}
```

---

4. API Integration

4.1 Venice AI – Chat Completions

· Endpoint: https://api.venice.ai/api/v1/chat/completions
· Auth: Bearer token (user’s secret key, stored in SharedPreferences)
· Request body (for non‑streaming reference):

```json
{
  "model": "venice-uncensored",
  "messages": [{"role": "system", "content": "..."}, ...],
  "temperature": 0.7,
  "top_p": 0.9,
  "top_k": 40,
  "presence_penalty": 0.3,
  "frequency_penalty": 0.3,
  "max_tokens": 300,
  "stream": true,
  "n": 1,
  "venice_parameters": {
    "enable_e2ee": true,
    "include_venice_system_prompt": false,
    "enable_web_search": "off",
    "enable_web_citations": false
  }
}
```

· Headers to monitor (rate limiting): x-ratelimit-remaining-requests, x-ratelimit-remaining-tokens, x-ratelimit-reset-requests, x-ratelimit-type
· Streaming: SSE (Server‑Sent Events). Each chunk contains choices[0].delta.content.

4.2 Pollinations AI – Image Generation

· Endpoint: https://gen.pollinations.ai/v1/images/generations
· Auth: Bearer token (user’s secret key)
· Request body:

```json
{
  "prompt": "string",
  "model": "zimage",
  "size": "1024x1024",
  "response_format": "b64_json",
  "seed": -1,
  "enhance": false
}
```

· Response: {"created": timestamp, "data": [{"b64_json": "base64..."}]}
· No rate limits (Pollinations does not enforce for secret keys). Handle 402 (balance) and generic errors.

---

5. Firestore Repositories

Implement the following classes (in com.nova.ai.data.repository):

· UserRepository – Firebase Auth wrapper (signup, login, logout, current user)
· PersonaRepository – CRUD for users/{userId}/personas
· BranchRepository – CRUD for branches and messages (including branching logic, copying messages, batch deletes)
· SummaryRepository – CRUD for users/{userId}/conversationBranches/{branchId}/summaries
· All Firestore operations must use the authenticated user’s ID and respect security rules.

---

6. Local Storage Utilities (No Room)

Create com.nova.ai.utils.LocalStorageManager with:

· SharedPreferences:
  · Keys: venice_api_key, pollinations_api_key, image_history (JSON array), theme_pref, chat_defaults
· File storage:
  · Image files: getCacheDir()/img_<timestamp>.png
  · Archived branches: getExternalFilesDir(null)/archived_branch_<branchId>_<timestamp>.json
  · Export file: user‑selected via CreateDocument intent; full JSON containing all personas, branches, messages, summaries, edit histories.
· Methods: save/load API keys, save/load image history, save/load archived branch, delete image history entry, export/import all user data.

---

7. Memory Management & Token Counting

Create com.nova.ai.utils.TokenCounter using JTokkit (EncodingType.CL100K_BASE).
Create com.nova.ai.utils.MemoryManager with:

· checkAndSummarizeIfNeeded(branchId) – called after each assistant message.
· If branch.tokenCount >= 24576 (75% of 32768):
  1. Fetch all messages in branch except last 20.
  2. Call Venice with summarization prompt: "Summarize the key facts, user preferences, and important context from this conversation in 300 tokens or less."
  3. Save summary as new document in summaries subcollection.
  4. Batch delete the summarized messages from Firestore.
  5. Update branch tokenCount.
· invalidateSummary(branchId) – called when a message is edited or deleted; triggers regeneration on next API call.

---

8. ViewModels (AndroidX Lifecycle)

Create in com.nova.ai.ui:

· ChatViewModel – handles sending messages, streaming, branch management, parameter adjustments, rate‑limit state, memory summarization.
· ImageViewModel – generation, history loading, reuse, deletion.
· PersonaListViewModel, PersonaEditorViewModel – CRUD operations.
· BranchListViewModel – loads branches for current user, handles new branch creation.

---

9. Activities & Fragments

Create the following (all using ViewBinding):

9.1 LoginActivity / RegisterActivity

· Email/Password forms.
· On success → MainActivity.

9.2 MainActivity

· BottomNavigationView with 3 tabs: Chats, Image, Settings.
· Each tab hosts a fragment: ChatListFragment, ImageGenFragment, SettingsFragment.

9.3 ChatActivity

· Toolbar with branch title and persona name.
· RecyclerView for messages (two view types).
· Input field, send button, auto‑complete (wand) button.
· Streaming: Show typing indicator; on first chunk, add empty assistant message and update text incrementally with Markwon.
· Long‑press menu on any message: Edit (dialog), Delete (confirm), Regenerate (assistant only).
· Parameter drawer (optional): sliders for temperature, top_p, etc., with reset to defaults button.

9.4 PersonaEditorActivity

· Form with all persona fields.
· Auto‑generate backstory button next to backstory field → opens preview dialog (Accept, Regenerate, Edit, Cancel).
· Save button writes to Firestore.
· Delete button with warning and branch handling (archive or delete).

9.5 ImageGenFragment (in MainActivity)

· Prompt input, seed input (number, -1 random), enhance checkbox.
· Generate button → loading → decode base64 to Bitmap → display.
· History section (RecyclerView) showing previous images with reuse button.
· Manual delete image from history (removes from SharedPreferences and deletes file).

9.6 SettingsFragment

· Venice API key field + Validate button (test request: max_tokens=5 with "Hi").
· Pollinations API key field + Validate button (tiny generation).
· Theme toggle (Light/Dark/Follow system) using AppCompatDelegate.
· Export all data button (triggers file save dialog).
· Import data button (triggers file picker, merges into Firestore).
· Reset chat parameters to defaults button.

---

10. Adapters

· ChatAdapter – two view types, uses Markwon to render assistant messages, supports streaming updates (replace last item incrementally).
· BranchListAdapter – shows branch title, persona name + avatar, timestamp, and “Branched from ...” label if applicable.
· ImageHistoryAdapter – thumbnail (Glide), prompt, parameters (seed, enhance), reuse button, delete button.

---

11. Auto‑Generation Logic Implementation

11.1 Auto‑Generate Backstory (in PersonaEditorViewModel)

· Input: short user prompt.
· Venice API call with system prompt: "Expand the following into a detailed, human‑like backstory of about 3 paragraphs (300‑500 tokens):" + user prompt. temperature=0.9, max_tokens=500.
· Show preview dialog (Accept → save to backstory field; Regenerate → call again; Edit → open editor with generated text; Cancel).

11.2 Auto‑Complete User Message (in ChatActivity)

· Trigger: wand button.
· Input: current partial text from input field + last 5‑10 messages from current branch.
· Venice API call with prompt: "Continue the user's message naturally, as if they were finishing their own thought. Do not add any extra commentary. Only output the continuation: " + partialText. temperature=0.8, max_tokens=100.
· Append the generated continuation to the input field (cursor at end). No automatic sending.

---

12. Rate Limiting & Error Handling (Venice Only)

12.1 Headers to Monitor

· x-ratelimit-type: global, api_key, user
· x-ratelimit-remaining-requests
· x-ratelimit-remaining-tokens
· x-ratelimit-reset-requests (Unix timestamp)

12.2 Behavior on 429

· Parse x-ratelimit-reset-requests, compute seconds until reset.
· Show countdown in UI (e.g., “Rate limit exceeded. Try again in Xs.”).
· Disable send button during countdown.
· If global: block all chat requests in the app.
· If api_key or user: block only requests for that key/user.
· Exponential backoff: Retry up to 3 times (delays: 1s, 2s, 4s) before permanent error.

12.3 Balance Errors (402)

· Show warning dialog with “Retry” button.
· On retry, first make a minimal test request (e.g., max_tokens=5 with "Hi") to check balance.
· If balance sufficient, resend original request; otherwise show permanent error.

12.4 Low Token/Request Warnings

· After each successful response, check remaining headers.
· If remaining < 15% of initial limit, show a toast warning once per hour per user.
· Do not block functionality.

12.5 Pollinations Errors

· No rate limits.
· On 402: same retry logic as Venice.
· On other HTTP errors: show error message with manual retry button.

---

13. Additional Implementation Requirements

· Markdown rendering: Use Markwon library; apply on each streaming chunk update to the assistant message TextView.
· Streaming SSE parsing: Use OkHttp’s ResponseBody and read line by line. Look for lines starting with data: . Parse JSON, extract choices[0].delta.content. Accumulate in StringBuilder.
· Token counting: Use JTokkit with EncodingType.CL100K_BASE. Count each message’s content before saving to Firestore.
· Network loss: Auto‑retry with user prompt when connection restored (for streaming requests).
· API key validation: On save, send minimal test request; show success/failure toast.
· Export/Import: Use ActivityResultContracts.CreateDocument and OpenDocument. Export all data as JSON; import merges into Firestore (skip duplicates by ID or ask user).
· Theme: Use AppCompatDelegate.setDefaultNightMode() with values: MODE_NIGHT_NO, MODE_NIGHT_YES, MODE_NIGHT_FOLLOW_SYSTEM.

---

14. No Play Store / No Room

· Do not include any Google Play Console setup, signing, or release steps.
· Do not use Room database. Use SharedPreferences + file storage as specified.

---

15. Deliverable for AI

The AI must output the complete Android Java project source code (all classes, resources, layouts, and manifest entries) that integrates with the existing skeleton. The code must be ready to compile and run without additional Firebase setup.