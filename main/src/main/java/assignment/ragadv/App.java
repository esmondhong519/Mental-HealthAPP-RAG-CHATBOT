package assignment.ragadv;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.DirectoryChooser;
import javafx.stage.Stage;
import javafx.util.Duration;
import javafx.scene.input.ScrollEvent;

import java.io.File;

public class App extends Application {

    // =======================
    // CONSTANTS
    // =======================
    private static final String ADMIN_PASSWORD = "12345678";
    private static final int MEMORY_TURNS = 6; // last 6 messages (3 user + 3 bot)

    // =======================
    // CORE
    // =======================
    private RagPipeline pipeline;

    // =======================
    // ADMIN (CENTER) CONTROLS
    // =======================
    private TextArea input;
    private TextArea rewritesArea;
    private TableView<RetrievalHit> hitsTable;
    private TextArea answerArea;
    private ChoiceBox<String> labelChoice;
    private TextField notesField;

    // =======================
    // RIGHT PANEL (SHARED)
    // =======================
    private VBox rightPanel;
    private Label docsDirLabel;
    private Label notesDirLabel;
    private Label lastIndexedLabel;
    private static final double RIGHT_PANEL_WIDTH = 320;

    // Chatbot: dynamic sources list in right panel
    private VBox chatbotSourcesListBox;

    // =======================
    // PAGES (CENTER STACK)
    // =======================
    private StackPane centerStack;
    private VBox homePage;
    private VBox ragPage;
    private VBox chatbotPage;
    private VBox settingsPage;
    private VBox adminPage;

    // =======================
    // NAV BUTTONS
    // =======================
    private Button homeNavBtn;
    private Button ragNavBtn;
    private Button chatNavBtn;
    private Button settingsNavBtn;
    private Button adminNavBtn;

    // =======================
    // USER RAG (KB PAGE)
    // =======================
    private TextField userQueryArea;
    private TextArea userAnswerArea;

    // =======================
    // CHATBOT PAGE CONTROLS
    // =======================
    private VBox chatMessagesBox;
    private ScrollPane chatScroll;
    private TextField chatInputField;
    private Label typingLabel;
    private final java.util.Deque<String> chatMemory = new java.util.ArrayDeque<>();

    // =======================
    // ADMIN AUTH + BOTTOM BAR
    // =======================
    private boolean isAdminUnlocked = false;
    private Label adminModeBadge;
    private HBox bottomBar;

    // =======================
    // APP START
    // =======================
    @Override
    public void start(Stage stage) {
        pipeline = new RagPipeline();

        BorderPane root = new BorderPane();
        root.setPadding(new Insets(0));
        root.getStyleClass().add("root");

        // Top
        root.setTop(buildTopBar());

        // Left nav
        root.setLeft(buildLeftNav());

        // Pages
        buildPages();
        centerStack = new StackPane(homePage, ragPage, chatbotPage, settingsPage, adminPage);
        root.setCenter(centerStack);

        // Right shared panel
        rightPanel = buildRightInfoPanel();
        root.setRight(rightPanel);

        // Bottom bar (Admin only)
        bottomBar = buildBottomBar();
        root.setBottom(bottomBar);
        bottomBar.setVisible(false);

        Scene scene = new Scene(root, 1100, 700);
        scene.getStylesheets().add(getClass().getResource("/style.css").toExternalForm());

        stage.setTitle("LYRA");
        stage.setScene(scene);
        stage.show();

        // Start at HOME
        showPage("HOME");
        setActiveNav(homeNavBtn);

        // Initial indexing
        pipeline.indexAll();
        setLastIndexedNow();
    }

    // =======================
    // TOP BAR
    // =======================
    private HBox buildTopBar() {
        HBox top = new HBox(16);
        top.setPadding(new Insets(12, 24, 12, 24));
        top.setAlignment(Pos.CENTER_LEFT);
        top.getStyleClass().add("topbar");

        Label title = new Label("LYRA");
        title.getStyleClass().add("app-title");

        Label subtitle = new Label("");
        subtitle.getStyleClass().add("app-subtitle");

        adminModeBadge = new Label("ADMIN MODE");
        adminModeBadge.getStyleClass().add("admin-badge");
        adminModeBadge.setVisible(false);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        TextField quickQuery = new TextField();
        quickQuery.setPromptText("Ask something...");
        quickQuery.getStyleClass().add("top-search-field");

        Button runQuick = new Button("Run");
        runQuick.getStyleClass().add("primary-button");

        quickQuery.setOnAction(e -> runQuick.fire());

        runQuick.setOnAction(e -> {
            String q = quickQuery.getText().trim();
            if (q.isEmpty()) return;

            showPage("RAG");
            setActiveNav(ragNavBtn);

            if (userQueryArea != null) {
                userQueryArea.setText(q);
            }
            runUserRag();
        });

        top.getChildren().addAll(title, subtitle, adminModeBadge, spacer, quickQuery, runQuick);
        return top;
    }

    // =======================
    // LEFT NAV
    // =======================
    private VBox buildLeftNav() {
        VBox nav = new VBox(8);
        nav.setPadding(new Insets(16, 12, 16, 16));
        nav.getStyleClass().add("sidebar");

        Label navTitle = new Label("");
        navTitle.getStyleClass().add("nav-title");

        homeNavBtn = new Button("Home");
        homeNavBtn.getStyleClass().add("nav-button");
        homeNavBtn.setOnAction(e -> {
            showPage("HOME");
            setActiveNav(homeNavBtn);
        });

        ragNavBtn = new Button("RAG Search");
        ragNavBtn.getStyleClass().add("nav-button");
        ragNavBtn.setOnAction(e -> {
            showPage("RAG");
            setActiveNav(ragNavBtn);
        });

        chatNavBtn = new Button("Chatbot");
        chatNavBtn.getStyleClass().add("nav-button");
        chatNavBtn.setOnAction(e -> {
            showPage("CHATBOT");
            setActiveNav(chatNavBtn);
        });

        settingsNavBtn = new Button("Settings");
        settingsNavBtn.getStyleClass().add("nav-button");
        settingsNavBtn.setOnAction(e -> {
            showPage("SETTINGS");
            setActiveNav(settingsNavBtn);
        });

        adminNavBtn = new Button("Admin");
        adminNavBtn.getStyleClass().add("nav-button");
        adminNavBtn.setOnAction(e -> {
            if (!isAdminUnlocked) {
                showAdminPasswordDialog();
            } else {
                showPage("ADMIN");
                setActiveNav(adminNavBtn);
            }
        });

        nav.getChildren().addAll(
                navTitle,
                homeNavBtn,
                ragNavBtn,
                chatNavBtn,
                settingsNavBtn,
                adminNavBtn
        );

        return nav;
    }

    private void setActiveNav(Button active) {
        if (homeNavBtn != null) homeNavBtn.getStyleClass().remove("nav-button-active");
        if (ragNavBtn != null) ragNavBtn.getStyleClass().remove("nav-button-active");
        if (chatNavBtn != null) chatNavBtn.getStyleClass().remove("nav-button-active");
        if (settingsNavBtn != null) settingsNavBtn.getStyleClass().remove("nav-button-active");
        if (adminNavBtn != null) adminNavBtn.getStyleClass().remove("nav-button-active");

        if (active != null && !active.getStyleClass().contains("nav-button-active")) {
            active.getStyleClass().add("nav-button-active");
        }
    }

    // =======================
    // BUILD ALL PAGES
    // =======================
    private void buildPages() {
        buildHomePage();
        buildRagUserPage();
        buildChatbotPage();
        buildSettingsPage();
        adminPage = buildAdminPage();
    }

    // =======================
    // HOME PAGE
    // =======================
    private void buildHomePage() {
        homePage = new VBox(16);
        homePage.setPadding(new Insets(16, 16, 16, 0));
        homePage.getStyleClass().add("center-wrapper");

        VBox card = new VBox(16);
        card.setPadding(new Insets(16));
        card.getStyleClass().add("main-card");

        HBox topicsRow = new HBox(24);
        topicsRow.setAlignment(Pos.CENTER);

        String[] topics = {"Exam Calm", "Sleep Reset", "Overthinking", "Social Ease", "Focus Refresh"};
        for (String t : topics) {
            VBox topicBox = new VBox(6);
            topicBox.setAlignment(Pos.CENTER);

            Region circle = new Region();
            circle.setPrefSize(70, 70);
            circle.getStyleClass().add("topic-circle");

            switch (t) {
                case "Exam Calm" -> circle.getStyleClass().add("story-blue");
                case "Sleep Reset" -> circle.getStyleClass().add("story-purple");
                case "Overthinking" -> circle.getStyleClass().add("story-orange");
                case "Social Ease" -> circle.getStyleClass().add("story-green");
                case "Focus Refresh" -> circle.getStyleClass().add("story-yellow");
            }

            Label label = new Label(t);
            label.getStyleClass().add("topic-label");

            topicBox.getChildren().addAll(circle, label);

            final String topicName = t;
            topicBox.setOnMouseClicked(e -> showStory(topicName));
            circle.setOnMouseClicked(e -> showStory(topicName));
            label.setOnMouseClicked(e -> showStory(topicName));
            topicBox.setPickOnBounds(true);

            topicsRow.getChildren().add(topicBox);
        }

        Label feedsLabel = new Label("FEEDS:");
        feedsLabel.getStyleClass().add("feeds-title");

        VBox feedsColumn = new VBox(12);

        VBox feed1 = buildFeedCard(
                "You Are Not Your Grades",
                "\"One exam cannot measure your potential. Your value is bigger than a number.\"",
                "",
                "Read more → Exam Stress Basics",
                false
        );

        VBox feed2 = buildFeedCard(
                "3–3–3 Grounding Rule",
                "\"Look at 3 things → Touch 3 things → Name 3 sounds.\"",
                "\"Helps calm your racing thoughts.\"",
                "Read more → Grounding Techniques",
                false
        );

        VBox feed3 = buildFeedCard(
                "30-Second Box Breathing",
                "\"Inhale 4 → Hold 4 → Exhale 4 → Hold 4.\"",
                "",
                "Read more → Breathing Exercises",
                true
        );

        feedsColumn.getChildren().addAll(feed1, feed2, feed3);

        card.getChildren().addAll(topicsRow, feedsLabel, feedsColumn);
        VBox.setVgrow(feedsColumn, Priority.ALWAYS);

        homePage.getChildren().add(card);
    }

    private VBox buildFeedCard(String title, String quote, String description, String readMoreText, boolean withPlayButton) {
        VBox card = new VBox(8);
        card.setPadding(new Insets(16));
        card.getStyleClass().add("feed-card");

        Label titleLabel = new Label(title);
        titleLabel.getStyleClass().add("feed-title");

        Label quoteLabel = new Label(quote);
        quoteLabel.getStyleClass().add("feed-quote");

        card.getChildren().addAll(titleLabel, quoteLabel);

        if (description != null && !description.isBlank()) {
            Label descLabel = new Label(description);
            descLabel.getStyleClass().add("feed-desc");
            card.getChildren().add(descLabel);
        }

        HBox bottomRow = new HBox(8);
        bottomRow.setAlignment(Pos.CENTER_RIGHT);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label readMoreLabel = new Label(readMoreText);
        readMoreLabel.getStyleClass().add("feed-readmore");

        if (withPlayButton) {
            Button playBtn = new Button("Play Clip");
            playBtn.getStyleClass().add("secondary-button");
            bottomRow.getChildren().addAll(playBtn, spacer, readMoreLabel);
        } else {
            bottomRow.getChildren().addAll(spacer, readMoreLabel);
        }

        card.getChildren().add(bottomRow);
        return card;
    }

    // =======================
    // RAG USER PAGE (KB)
    // =======================
    private void buildRagUserPage() {
        ragPage = new VBox(12);
        ragPage.setPadding(new Insets(16, 16, 16, 0));
        ragPage.getStyleClass().add("center-wrapper");

        VBox card = new VBox(14);
        card.setPadding(new Insets(16));
        card.getStyleClass().add("main-card");

        Label title = new Label("KNOWLEDGE BASE");
        title.getStyleClass().add("kb-title");

        userQueryArea = new TextField();
        userQueryArea.setPromptText("SEARCH...");
        userQueryArea.getStyleClass().addAll("chat-input", "kb-search");
        userQueryArea.setOnAction(e -> runUserRag());

        Label catLabel = new Label("CATEGORIES:");
        catLabel.getStyleClass().add("kb-subtitle");

        HBox chipsRow = new HBox(10,
                buildChip("Understanding Stress"),
                buildChip("Exam Anxiety"),
                buildChip("Overthinking"),
                buildChip("Coping Tools")
        );
        chipsRow.setAlignment(Pos.CENTER_LEFT);

        Label resultsLabel = new Label("RESULTS:");
        resultsLabel.getStyleClass().add("kb-subtitle");

        userAnswerArea = new TextArea();
        userAnswerArea.setEditable(false);
        userAnswerArea.setWrapText(true);
        userAnswerArea.getStyleClass().add("chat-input");
        userAnswerArea.setPrefRowCount(18);
        VBox.setVgrow(userAnswerArea, Priority.ALWAYS);

        card.getChildren().addAll(title, userQueryArea, catLabel, chipsRow, resultsLabel, userAnswerArea);

        ragPage.getChildren().add(card);
        VBox.setVgrow(card, Priority.ALWAYS);
    }

    private Button buildChip(String text) {
        Button b = new Button(text);
        b.getStyleClass().add("kb-chip");
        b.setOnAction(e -> {
            if (userQueryArea != null && userQueryArea.getText().isBlank()) {
                userQueryArea.setText(text);
            }
            runUserRag();
        });
        return b;
    }

    // =======================
    // CHATBOT PAGE
    // =======================
    private void buildChatbotPage() {
        chatbotPage = new VBox(12);
        chatbotPage.setPadding(new Insets(16, 16, 16, 0));
        chatbotPage.getStyleClass().add("center-wrapper");

        VBox card = new VBox(10);
        card.setPadding(new Insets(16));
        card.getStyleClass().add("main-card");

        Label title = new Label("Chatbot");
        title.getStyleClass().add("section-title");

        Button newChatBtn = new Button("＋ New Chat");
        newChatBtn.getStyleClass().add("secondary-button");
        newChatBtn.setOnAction(e -> startNewChat());

        HBox titleRow = new HBox(10, title, newChatBtn);
        titleRow.setAlignment(Pos.CENTER_LEFT);

        chatMessagesBox = new VBox(10);
        chatMessagesBox.setPadding(new Insets(12));

        chatScroll = new ScrollPane(chatMessagesBox);
        chatScroll.setFitToWidth(true);
        chatScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        chatScroll.setVbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        chatScroll.getStyleClass().add("chat-scroll");
        VBox.setVgrow(chatScroll, Priority.ALWAYS);

        typingLabel = new Label("");
        typingLabel.getStyleClass().add("typing-label");
        typingLabel.setVisible(false);

        chatInputField = new TextField();
        chatInputField.setPromptText("Type a message…");
        chatInputField.getStyleClass().add("chat-input");

        Button sendBtn = new Button("➤");
        sendBtn.getStyleClass().add("send-button");

        chatInputField.setOnAction(e -> sendBtn.fire());

        sendBtn.setOnAction(e -> {
            String msg = chatInputField.getText().trim();
            if (msg.isEmpty()) return;

            addChatBubble(msg, true);
            chatInputField.clear();

            sendBtn.setDisable(true);
            setTyping(true);

            String prompt = memoryAsContext() + "User message: " + msg;

            javafx.concurrent.Task<RagResult> task = new javafx.concurrent.Task<>() {
                @Override
                protected RagResult call() {
                    return pipeline.run(prompt);
                }
            };

            task.setOnSucceeded(ev -> {
                RagResult result = task.getValue();

                addBotBubbleWithRating(msg, result);
                updateChatbotSourcesUsed(result.hits());

                remember("User: " + msg);
                remember("Bot: " + result.answer());

                setTyping(false);
                sendBtn.setDisable(false);
            });

            task.setOnFailed(ev -> {
                addChatBubble("Sorry — something went wrong running the model.", false);
                setTyping(false);
                sendBtn.setDisable(false);
            });

            new Thread(task).start();
        });

        HBox bottomRow = new HBox(8, chatInputField, sendBtn);
        HBox.setHgrow(chatInputField, Priority.ALWAYS);

        card.getChildren().addAll(titleRow, chatScroll, typingLabel, bottomRow);
        chatbotPage.getChildren().add(card);
        VBox.setVgrow(card, Priority.ALWAYS);

        addChatBubble("Hi! I’m LYRA. Ask me anything 🙂", false);
        startNewChat();
    }

    // =======================
    // SETTINGS PAGE
    // =======================
    private void buildSettingsPage() {
        settingsPage = new VBox(12);
        settingsPage.setPadding(new Insets(16, 16, 16, 0));
        settingsPage.getStyleClass().add("center-wrapper");

        VBox wrap = new VBox(14);
        wrap.getStyleClass().add("settings-wrap");

        Label title = new Label("SETTINGS");
        title.getStyleClass().add("settings-header");

        HBox profileCard = new HBox(16);
        profileCard.setAlignment(Pos.CENTER_LEFT);
        profileCard.setPadding(new Insets(18));
        profileCard.getStyleClass().add("settings-profile-card");

        Region avatar = new Region();
        avatar.setPrefSize(64, 64);
        avatar.getStyleClass().add("settings-avatar");

        Label editBadge = new Label("✎");
        editBadge.getStyleClass().add("settings-edit-badge");
        StackPane avatarStack = new StackPane(avatar, editBadge);
        StackPane.setAlignment(editBadge, Pos.TOP_RIGHT);

        VBox profileText = new VBox(4);
        Label name = new Label("John Smith");
        name.getStyleClass().add("settings-name");
        Label editInfo = new Label("Edit info");
        editInfo.getStyleClass().add("settings-edit-link");
        profileText.getChildren().addAll(name, editInfo);

        profileCard.getChildren().addAll(avatarStack, profileText);

        VBox menuCard = new VBox(0);
        menuCard.setPadding(new Insets(10));
        menuCard.getStyleClass().add("settings-menu-card");

        menuCard.getChildren().addAll(
                buildSettingsRow("Notifications", () -> showInfo("Open Notifications")),
                buildSettingsRow("App Appearance", () -> showInfo("Open Appearance")),
                buildSettingsRow("Privacy & Security", () -> showInfo("Open Privacy & Security")),
                buildSettingsRow("Help & Support", () -> showInfo("Open Help & Support")),
                buildSettingsRow("About", () -> showInfo("Open About"))
        );

        VBox.setVgrow(menuCard, Priority.ALWAYS);

        wrap.getChildren().addAll(title, profileCard, menuCard);
        settingsPage.getChildren().add(wrap);
        VBox.setVgrow(wrap, Priority.ALWAYS);
    }

    private HBox buildSettingsRow(String text, Runnable onClick) {
        Label label = new Label(text);
        label.getStyleClass().add("settings-row-text");

        Label chevron = new Label("›");
        chevron.getStyleClass().add("settings-row-chevron");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox row = new HBox(10, label, spacer, chevron);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(16, 14, 16, 14));
        row.getStyleClass().add("settings-row");

        row.setOnMouseClicked(e -> onClick.run());
        return row;
    }

    // =======================
    // ADMIN PAGE (CENTER)
    // =======================
    private VBox buildAdminPage() {
        VBox wrapper = new VBox(12);
        wrapper.setPadding(new Insets(16, 16, 16, 0));
        wrapper.getStyleClass().add("center-wrapper");

        VBox card = new VBox(14);
        card.setPadding(new Insets(16));
        card.getStyleClass().add("main-card");

        Label header = new Label("Admin RAG Console");
        header.getStyleClass().add("section-title");

        HBox setupRow = new HBox(10);
        setupRow.setAlignment(Pos.CENTER_LEFT);
        setupRow.getStyleClass().add("admin-setup-row");

        Button chooseDocs = new Button("Set Docs Dir");
        chooseDocs.getStyleClass().add("secondary-button");
        chooseDocs.setOnAction(e -> chooseDir("docs"));

        Button chooseNotes = new Button("Set Notes Dir");
        chooseNotes.getStyleClass().add("secondary-button");
        chooseNotes.setOnAction(e -> chooseDir("notes"));

        Button indexBtn = new Button("(Re)Index");
        indexBtn.getStyleClass().add("secondary-button");
        indexBtn.setOnAction(e -> {
            pipeline.reindexAll();
            setLastIndexedNow();
            showInfo("Indexed documents.");
        });

        setupRow.getChildren().addAll(chooseDocs, chooseNotes, indexBtn);

        VBox queryArea = new VBox(8);
        queryArea.getStyleClass().add("query-area");

        input = new TextArea();
        input.setPromptText("Ask something grounded in your local corpus…");
        input.setPrefRowCount(3);
        input.getStyleClass().add("pill-textarea");

        HBox runRow = new HBox(10);
        runRow.setAlignment(Pos.CENTER_RIGHT);

        Button runBtn = new Button("Run RAG");
        runBtn.getStyleClass().add("primary-button");
        runBtn.setOnAction(e -> runRag());

        runRow.getChildren().add(runBtn);
        queryArea.getChildren().addAll(input, runRow);

        TabPane tabs = new TabPane();
        tabs.getStyleClass().add("main-tabs");

        answerArea = new TextArea();
        answerArea.setEditable(false);
        answerArea.getStyleClass().add("answer-area");
        answerArea.setWrapText(true);
        answerArea.setPrefRowCount(10);
        answerArea.setScrollTop(0);
        answerArea.setScrollLeft(0);
        answerArea.addEventFilter(ScrollEvent.ANY, e -> e.consume());
        Tab answerTab = new Tab("Answer", answerArea);
        answerTab.setClosable(false);

        rewritesArea = new TextArea();
        rewritesArea.setEditable(false);
        rewritesArea.getStyleClass().add("code-area");
        Tab rewritesTab = new Tab("Rewrites", rewritesArea);
        rewritesTab.setClosable(false);

        hitsTable = Ui.buildHitsTable();
        VBox hitsWrap = new VBox(hitsTable);
        hitsWrap.getStyleClass().add("hits-wrapper");
        Tab hitsTab = new Tab("Retrieved", hitsWrap);
        hitsTab.setClosable(false);

        tabs.getTabs().addAll(answerTab, rewritesTab, hitsTab);
        VBox.setVgrow(tabs, Priority.ALWAYS);

        card.getChildren().addAll(header, setupRow, queryArea, tabs);

        wrapper.getChildren().add(card);
        VBox.setVgrow(card, Priority.ALWAYS);

        return wrapper;
    }

    // =======================
    // RIGHT PANEL (SHARED)
    // =======================
    private VBox buildRightInfoPanel() {
        rightPanel = new VBox(12);
        rightPanel.setPadding(new Insets(16, 16, 16, 0));
        rightPanel.getStyleClass().add("right-panel");

        rightPanel.setMinWidth(RIGHT_PANEL_WIDTH);
        rightPanel.setPrefWidth(RIGHT_PANEL_WIDTH);
        rightPanel.setMaxWidth(RIGHT_PANEL_WIDTH);

        rightPanel.setFillWidth(true);

        updateRightPanelForPage("HOME");
        return rightPanel;
    }


    private void updateRightPanelForPage(String page) {
        if (rightPanel == null) return;

        rightPanel.getChildren().clear();

        switch (page) {
            case "HOME" -> buildHomeRightPanel();
            case "RAG" -> buildRagRightPanel();
            case "CHATBOT" -> buildChatbotRightPanel();
            case "SETTINGS" -> buildSettingsRightPanel();
            case "ADMIN" -> buildAdminRightPanel();
        }
    }

    private void buildHomeRightPanel() {
        VBox dailyCard = new VBox(8);
        dailyCard.setPadding(new Insets(16));
        dailyCard.getStyleClass().add("info-card");

        Label dailyTitle = new Label("☀️ Daily Affirmation");
        dailyTitle.getStyleClass().add("info-title");

        Label dailyText = new Label("\"You are doing the best you can.\"");
        dailyText.getStyleClass().add("info-tip");

        dailyCard.getChildren().addAll(dailyTitle, dailyText);

        VBox toolsCard = new VBox(6);
        toolsCard.setPadding(new Insets(16));
        toolsCard.getStyleClass().add("info-card");

        Label toolsTitle = new Label("🧘 Quick Tools");
        toolsTitle.getStyleClass().add("info-title");

        Label t1 = new Label("30 sec Breathing Timer");
        Label t2 = new Label("3–3–3 Grounding Steps");
        Label t3 = new Label("Drink Water Reminder");
        Label t4 = new Label("Mood Checker");
        t1.getStyleClass().add("info-tip");
        t2.getStyleClass().add("info-tip");
        t3.getStyleClass().add("info-tip");
        t4.getStyleClass().add("info-tip");

        toolsCard.getChildren().addAll(toolsTitle, t1, t2, t3, t4);

        VBox forYouCard = new VBox(6);
        forYouCard.setPadding(new Insets(16));
        forYouCard.getStyleClass().add("info-card");

        Label forYouTitle = new Label("⭐ For You");
        forYouTitle.getStyleClass().add("info-title");

        Label fy1 = new Label("\"Exam Stress Basics\"");
        Label fy2 = new Label("\"Sleep Hygiene Tips\"");
        fy1.getStyleClass().add("info-tip");
        fy2.getStyleClass().add("info-tip");

        forYouCard.getChildren().addAll(forYouTitle, fy1, fy2);

        VBox footer = new VBox(2);
        footer.setPadding(new Insets(8, 4, 0, 4));
        Label links = new Label("About · Help · Press · API · Jobs · Privacy · Terms");
        Label copy = new Label("© 2025 LYRA");
        links.getStyleClass().add("info-tip");
        copy.getStyleClass().add("info-tip");
        footer.getChildren().addAll(links, copy);

        rightPanel.getChildren().addAll(dailyCard, toolsCard, forYouCard, footer);
    }

    private void buildRagRightPanel() {
        VBox related = new VBox(8);
        related.setPadding(new Insets(16));
        related.getStyleClass().add("info-card");

        Label relatedTitle = new Label("🔗 Related Articles");
        relatedTitle.getStyleClass().add("info-title");

        Label ra1 = new Label("Breathing Exercises 101");
        Label ra2 = new Label("Overthinking Explained");
        ra1.getStyleClass().add("info-tip");
        ra2.getStyleClass().add("info-tip");

        related.getChildren().addAll(relatedTitle, ra1, ra2);

        VBox tags = new VBox(10);
        tags.setPadding(new Insets(16));
        tags.getStyleClass().add("info-card");

        Label tagsTitle = new Label("📌 Tags");
        tagsTitle.getStyleClass().add("info-title");

        HBox tagRow = new HBox(10, tagPill("#stress"), tagPill("#anxiety"), tagPill("#sleep"));
        tags.getChildren().addAll(tagsTitle, tagRow);

        VBox fav = new VBox(8);
        fav.setPadding(new Insets(16));
        fav.getStyleClass().add("info-card");

        Label favTitle = new Label("⭐ Your Favourites");
        favTitle.getStyleClass().add("info-title");

        Label f1 = new Label("- Grounding Techniques");
        f1.getStyleClass().add("info-tip");
        fav.getChildren().addAll(favTitle, f1);

        VBox summary = new VBox(8);
        summary.setPadding(new Insets(16));
        summary.getStyleClass().add("info-card");

        Label sumTitle = new Label("📝 Quick Summary");
        sumTitle.getStyleClass().add("info-title");

        Label sumText = new Label("“Exam anxiety is caused by…”");
        sumText.getStyleClass().add("info-tip");
        sumText.setWrapText(true);

        summary.getChildren().addAll(sumTitle, sumText);

        VBox footer = new VBox(2);
        footer.setPadding(new Insets(8, 4, 0, 4));
        Label links = new Label("About · Help · Press · API · Jobs · Privacy · Terms");
        Label copy = new Label("© 2025 LYRA");
        links.getStyleClass().add("info-tip");
        copy.getStyleClass().add("info-tip");
        footer.getChildren().addAll(links, copy);

        rightPanel.getChildren().addAll(related, tags, fav, summary, footer);
    }

    private Label tagPill(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("kb-tag");
        return l;
    }

    private void buildChatbotRightPanel() {
        VBox sourcesCard = new VBox(8);
        sourcesCard.setPadding(new Insets(16));
        sourcesCard.getStyleClass().add("info-card");

        Label sourcesTitle = new Label("📚 Sources Used");
        sourcesTitle.getStyleClass().add("info-title");

        chatbotSourcesListBox = new VBox(6);
        Label placeholder = new Label("• (No sources yet)");
        placeholder.getStyleClass().add("info-tip");
        chatbotSourcesListBox.getChildren().add(placeholder);

        placeholder.setWrapText(true);
        placeholder.setMaxWidth(RIGHT_PANEL_WIDTH - 24);

        sourcesCard.getChildren().addAll(sourcesTitle, chatbotSourcesListBox);

        VBox promptsCard = new VBox(8);
        promptsCard.setPadding(new Insets(16));
        promptsCard.getStyleClass().add("info-card");

        Label promptsTitle = new Label("💡 Suggested Prompts");
        promptsTitle.getStyleClass().add("info-title");

        Label p1 = new Label("“How do I calm down fast?”");
        Label p2 = new Label("“Why do I overthink?”");
        Label p3 = new Label("“How do I breathe properly?”");
        p1.getStyleClass().add("info-tip");
        p2.getStyleClass().add("info-tip");
        p3.getStyleClass().add("info-tip");

        p1.setOnMouseClicked(e -> chatInputField.setText("How do I calm down fast?"));
        p2.setOnMouseClicked(e -> chatInputField.setText("Why do I overthink?"));
        p3.setOnMouseClicked(e -> chatInputField.setText("How do I breathe properly?"));

        promptsCard.getChildren().addAll(promptsTitle, p1, p2, p3);

        VBox toolsCard = new VBox(8);
        toolsCard.setPadding(new Insets(16));
        toolsCard.getStyleClass().add("info-card");

        Label toolsTitle = new Label("🧘 Quick Calming Tools");
        toolsTitle.getStyleClass().add("info-title");

        Label t1 = new Label("• Box Breathing");
        Label t2 = new Label("• 3-3-3 Rule");
        t1.getStyleClass().add("info-tip");
        t2.getStyleClass().add("info-tip");

        toolsCard.getChildren().addAll(toolsTitle, t1, t2);

        VBox footer = new VBox(2);
        footer.setPadding(new Insets(8, 4, 0, 4));
        Label links = new Label("About · Help · Press · API · Jobs · Privacy · Terms");
        Label copy = new Label("© 2025 LYRA");
        links.getStyleClass().add("info-tip");
        copy.getStyleClass().add("info-tip");
        footer.getChildren().addAll(links, copy);

        rightPanel.getChildren().addAll(sourcesCard, promptsCard, toolsCard, footer);
    }

    private void buildSettingsRightPanel() {
        VBox profile = new VBox(8);
        profile.setPadding(new Insets(16));
        profile.getStyleClass().add("info-card");

        Label pTitle = new Label("👤 Profile Overview");
        pTitle.getStyleClass().add("info-title");

        Label p1 = new Label("Name: John Smith");
        Label p2 = new Label("Mode: User");
        p1.getStyleClass().add("info-tip");
        p2.getStyleClass().add("info-tip");

        profile.getChildren().addAll(pTitle, p1, p2);

        VBox privacy = new VBox(8);
        privacy.setPadding(new Insets(16));
        privacy.getStyleClass().add("info-card");

        Label prTitle = new Label("🔒 Privacy Shortcuts");
        prTitle.getStyleClass().add("info-title");

        Label pr1 = new Label("Clear local data");
        Label pr2 = new Label("Reset mood history");
        Label pr3 = new Label("Reminder");
        Label pr4 = new Label("“Your data stays local.”");

        pr1.getStyleClass().add("info-tip");
        pr2.getStyleClass().add("info-tip");
        pr3.getStyleClass().add("info-subtitle");
        pr4.getStyleClass().add("info-tip");
        pr4.setWrapText(true);

        privacy.getChildren().addAll(prTitle, pr1, pr2, pr3, pr4);

        VBox help = new VBox(8);
        help.setPadding(new Insets(16));
        help.getStyleClass().add("info-card");

        Label hTitle = new Label("❓ Help & Support");
        hTitle.getStyleClass().add("info-title");

        Label h1 = new Label("FAQ");
        Label h2 = new Label("Contact Admin");
        h1.getStyleClass().add("info-tip");
        h2.getStyleClass().add("info-tip");

        help.getChildren().addAll(hTitle, h1, h2);

        VBox footer = new VBox(2);
        footer.setPadding(new Insets(8, 4, 0, 4));
        Label links = new Label("About · Help · Press · API · Jobs · Privacy · Terms");
        Label copy = new Label("© 2025 LYRA");
        links.getStyleClass().add("info-tip");
        copy.getStyleClass().add("info-tip");
        footer.getChildren().addAll(links, copy);

        rightPanel.getChildren().addAll(profile, privacy, help, footer);
    }

    private void buildAdminRightPanel() {
        rightPanel.getChildren().clear();

        VBox statusCard = new VBox(8);
        statusCard.setPadding(new Insets(16));
        statusCard.getStyleClass().add("info-card");

        Label statusTitle = new Label("📂 Corpus Status");
        statusTitle.getStyleClass().add("info-title");

        docsDirLabel = new Label("⚠️ Docs directory: (not set)");
        notesDirLabel = new Label("⚠️ Notes directory: (not set)");
        docsDirLabel.getStyleClass().add("info-label");
        notesDirLabel.getStyleClass().add("info-label");

        lastIndexedLabel = new Label("Last indexed: (not yet)");
        lastIndexedLabel.getStyleClass().add("info-tip");

        statusCard.getChildren().addAll(statusTitle, docsDirLabel, notesDirLabel, lastIndexedLabel);

        VBox actionCard = new VBox(8);
        actionCard.setPadding(new Insets(16));
        actionCard.getStyleClass().add("info-card");

        Label actionTitle = new Label("⚡ Quick Actions");
        actionTitle.getStyleClass().add("info-title");

        Button reindexBtn = new Button("Re-index Knowledge Base");
        reindexBtn.getStyleClass().add("secondary-button");
        reindexBtn.setMaxWidth(Double.MAX_VALUE);
        reindexBtn.setOnAction(e -> {
            pipeline.indexAll();
            setLastIndexedNow();
            showInfo("Knowledge base re-indexed.");
        });

        actionCard.getChildren().addAll(actionTitle, reindexBtn);

        VBox tipsCard = new VBox(8);
        tipsCard.setPadding(new Insets(16));
        tipsCard.getStyleClass().add("info-card");

        Label tipsTitle = new Label("💡 Admin Tips");
        tipsTitle.getStyleClass().add("info-title");

        Label tip1 = new Label("• Re-index after adding or editing files.");
        Label tip2 = new Label("• Use labels to evaluate answer quality.");
        Label tip3 = new Label("• Notes usually rank higher than docs.");
        tip1.getStyleClass().add("info-tip");
        tip2.getStyleClass().add("info-tip");
        tip3.getStyleClass().add("info-tip");

        tipsCard.getChildren().addAll(tipsTitle, tip1, tip2, tip3);

        VBox footer = new VBox(2);
        footer.setPadding(new Insets(8, 4, 0, 4));
        Label links = new Label("About · Help · Press · API · Jobs · Privacy · Terms");
        Label copy = new Label("© 2025 LYRA");
        links.getStyleClass().add("info-tip");
        copy.getStyleClass().add("info-tip");
        footer.getChildren().addAll(links, copy);

        rightPanel.getChildren().addAll(statusCard, actionCard, tipsCard, footer);
        updateCorpusStatusLabels();
    }

    // =======================
    // BOTTOM BAR (ADMIN ONLY)
    // =======================
    private HBox buildBottomBar() {
        HBox bottom = new HBox(10);
        bottom.setPadding(new Insets(10, 24, 10, 24));
        bottom.setAlignment(Pos.CENTER_LEFT);
        bottom.getStyleClass().add("bottom-bar");

        Label labelLbl = new Label("Label:");
        labelLbl.getStyleClass().add("bottom-label");

        labelChoice = new ChoiceBox<>();
        labelChoice.getItems().addAll("Unlabeled", "Correct", "Partially correct", "Incorrect");
        labelChoice.setValue("Unlabeled");
        labelChoice.getStyleClass().add("label-choice");

        Label notesLbl = new Label("Notes:");
        notesLbl.getStyleClass().add("bottom-label");

        notesField = new TextField();
        notesField.setPromptText("Notes / rationale");
        notesField.getStyleClass().add("notes-field");
        HBox.setHgrow(notesField, Priority.ALWAYS);

        Button exportBtn = new Button("Export CSV");
        exportBtn.getStyleClass().add("export-button");
        exportBtn.setOnAction(e -> {
            pipeline.getEvalStore().exportCsv();
            showInfo("Exported to ./eval/eval.csv");
        });

        bottom.getChildren().addAll(labelLbl, labelChoice, notesLbl, notesField, exportBtn);
        return bottom;
    }

    // =======================
    // PAGE SWITCHING
    // =======================
    private void showPage(String name) {
        if (centerStack == null) return;

        centerStack.getChildren().forEach(node -> node.setVisible(false));

        switch (name) {
            case "HOME" -> {
                if (homePage != null) homePage.setVisible(true);
            }
            case "RAG" -> {
                if (ragPage != null) ragPage.setVisible(true);
            }
            case "CHATBOT" -> {
                if (chatbotPage != null) chatbotPage.setVisible(true);
            }
            case "SETTINGS" -> {
                if (settingsPage != null) settingsPage.setVisible(true);
            }
            case "ADMIN" -> {
                if (adminPage != null) adminPage.setVisible(true);
            }
        }

        updateRightPanelForPage(name);

        if (bottomBar != null) {
            bottomBar.setVisible("ADMIN".equals(name));
        }

        updateAdminBadge("ADMIN".equals(name) && isAdminUnlocked);
    }

    // =======================
    // RAG LOGIC
    // =======================
    private void runRag() {
        String q = input.getText().trim();
        if (q.isEmpty()) return;

        RagResult result = pipeline.run(q);

        StringBuilder sb = new StringBuilder();
        for (String r : result.rewrites()) sb.append("• ").append(r).append("\n");
        rewritesArea.setText(sb.toString().trim());

        hitsTable.getItems().clear();
        hitsTable.getItems().addAll(result.hits());

        answerArea.setText(result.answer());

        pipeline.getEvalStore().add(new EvalRecord(
                q, result.rewrites(), result.answer(), result.hits(),
                labelChoice.getValue(), notesField.getText().trim()
        ));
    }

    private void runUserRag() {
        String q = userQueryArea.getText().trim();
        if (q.isEmpty()) return;

        userAnswerArea.setText("Searching your knowledge base…");

        javafx.concurrent.Task<RagResult> task = new javafx.concurrent.Task<>() {
            @Override
            protected RagResult call() {
                return pipeline.run(q);
            }
        };

        task.setOnSucceeded(ev -> userAnswerArea.setText(task.getValue().answer()));
        task.setOnFailed(ev -> userAnswerArea.setText("Sorry — something went wrong running the search."));

        new Thread(task).start();
    }

    private void chooseDir(String which) {
        DirectoryChooser dc = new DirectoryChooser();
        dc.setTitle("Choose " + which + " directory");
        File f = dc.showDialog(null);

        if (f != null && f.isDirectory()) {
            if (which.equals("docs")) {
                pipeline.setDocsDir(f);
                if (docsDirLabel != null) {
                    docsDirLabel.setText("Docs directory: " + f.getAbsolutePath());
                }
            } else {
                pipeline.setNotesDir(f);
                if (notesDirLabel != null) {
                    notesDirLabel.setText("Notes directory: " + f.getAbsolutePath());
                }
            }

            showInfo("Set " + which + " directory: " + f.getAbsolutePath());
            updateCorpusStatusLabels();
        }
    }

    private void updateCorpusStatusLabels() {
        if (docsDirLabel == null || notesDirLabel == null) return;

        String docsText = docsDirLabel.getText();
        if (docsText != null && !docsText.contains("(not set)")) {
            docsDirLabel.setText("✅ " + docsText.replaceFirst("^(✅\\s+|⚠️\\s+)?", ""));
        } else {
            docsDirLabel.setText("⚠️ Docs directory: (not set)");
        }

        String notesText = notesDirLabel.getText();
        if (notesText != null && !notesText.contains("(not set)")) {
            notesDirLabel.setText("✅ " + notesText.replaceFirst("^(✅\\s+|⚠️\\s+)?", ""));
        } else {
            notesDirLabel.setText("⚠️ Notes directory: (not set)");
        }
    }

    private void setLastIndexedNow() {
        if (lastIndexedLabel == null) return;

        String time = java.time.LocalDateTime.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"));

        lastIndexedLabel.setText("Last indexed: " + time);
    }

    // =======================
    // ADMIN AUTH
    // =======================
    private void showAdminPasswordDialog() {
        TextInputDialog dialog = new TextInputDialog();
        dialog.setTitle("Admin Login");
        dialog.setHeaderText("Enter Admin Password");
        dialog.setContentText("Password:");

        dialog.showAndWait().ifPresent(input -> {
            if (ADMIN_PASSWORD.equals(input)) {
                isAdminUnlocked = true;
                showInfo("Admin Access Granted ✅");
                showPage("ADMIN");
                setActiveNav(adminNavBtn);
            } else {
                showInfo("Incorrect password ❌");
            }
        });
    }

    private void updateAdminBadge(boolean isAdmin) {
        if (adminModeBadge != null) {
            adminModeBadge.setVisible(isAdmin);
        }
    }

    // =======================
    // STORY POPUP
    // =======================
    private Stage currentPopup = null;
    private int currentSlideIndex = 0;

    private void showStory(String topic) {
        if (currentPopup != null && currentPopup.isShowing()) {
            currentPopup.close();
        }

        Stage popup = new Stage();
        popup.setTitle(topic + " Story");

        StackPane root = new StackPane();
        root.setPadding(new Insets(25));
        root.getStyleClass().add("story-popup");

        VBox contentBox = new VBox(18);
        contentBox.setAlignment(Pos.CENTER);

        Label titleLabel = new Label(topic);
        titleLabel.getStyleClass().add("story-title");

        Label contentLabel = new Label();
        contentLabel.setWrapText(true);
        contentLabel.setTextAlignment(javafx.scene.text.TextAlignment.CENTER);
        contentLabel.getStyleClass().add("story-content");

        contentBox.getChildren().addAll(titleLabel, contentLabel);
        root.getChildren().add(contentBox);

        Scene scene = new Scene(root, 520, 360);
        scene.getStylesheets().add(getClass().getResource("/style.css").toExternalForm());
        popup.setScene(scene);

        String[] slides;
        String[] colors;

        switch (topic) {
            case "Exam Calm" -> {
                slides = new String[]{
                        "You don’t need to panic.\nYou’re already trying your best 💙",
                        "One exam cannot define your future.\nYou are more than a grade 🌱",
                        "Breathe slowly.\nYou’ve survived harder days 🌤️"
                };
                colors = new String[]{"#3B82F6", "#10B981", "#0EA5E9"};
            }
            case "Sleep Reset" -> {
                slides = new String[]{
                        "Try sleeping at the same time tonight 🌙",
                        "Put your phone down gently.\nYour mind deserves rest ✨",
                        "Good sleep = better emotions 💗"
                };
                colors = new String[]{"#6366F1", "#8B5CF6", "#EC4899"};
            }
            case "Overthinking" -> {
                slides = new String[]{
                        "Your thoughts are loud,\nbut they are not facts 🧠",
                        "You don’t need to fix everything tonight 💭",
                        "Rest your mind.\nTomorrow is another chance 🌼"
                };
                colors = new String[]{"#F97316", "#F59E0B", "#FB7185"};
            }
            case "Social Ease" -> {
                slides = new String[]{
                        "You don’t need to impress anyone 💛",
                        "Being quiet is not a weakness 🌷",
                        "The right people will feel safe with you 🤍"
                };
                colors = new String[]{"#22C55E", "#14B8A6", "#06B6D4"};
            }
            case "Focus Refresh" -> {
                slides = new String[]{
                        "Let’s try 25 minutes of focus ⏳",
                        "Remove just ONE distraction today ✔️",
                        "Small progress is still progress 🟢"
                };
                colors = new String[]{"#FACC15", "#EAB308", "#84CC16"};
            }
            default -> {
                slides = new String[]{
                        "You are safe here 💖",
                        "You are doing better than you think 🌈"
                };
                colors = new String[]{"#8B5CF6", "#EC4899"};
            }
        }

        contentLabel.setText(slides[0]);
        root.setStyle("-fx-background-color: " + colors[0] + ";");

        root.setOnMouseClicked(e -> {
            currentSlideIndex++; // Increment the slide index
            if (currentSlideIndex >= slides.length) {
                currentSlideIndex = 0;
            }

            // Update the content for the next slide
            contentLabel.setText(slides[currentSlideIndex]);
            root.setStyle("-fx-background-color: " + colors[currentSlideIndex] + ";");
        });

        currentPopup = popup;
        popup.show();
    }

    // =======================
    // CHATBOT HELPERS
    // =======================
    private void remember(String line) {
        chatMemory.addLast(line);
        while (chatMemory.size() > MEMORY_TURNS) {
            chatMemory.removeFirst();
        }
    }

    private String memoryAsContext() {
        if (chatMemory.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        sb.append("Conversation so far:\n");
        for (String s : chatMemory) sb.append("- ").append(s).append("\n");
        sb.append("\n");
        return sb.toString();
    }

    private void addChatBubble(String text, boolean isUser) {
        Label msg = new Label(text);
        msg.setWrapText(true);
        msg.setMaxWidth(520);
        msg.getStyleClass().add(isUser ? "bubble-user" : "bubble-bot");

        HBox row = new HBox(msg);
        row.setAlignment(isUser ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        row.setPadding(new Insets(2, 0, 2, 0));

        chatMessagesBox.getChildren().add(row);
        javafx.application.Platform.runLater(() -> chatScroll.setVvalue(1.0));
    }

    private void setTyping(boolean on) {
        if (typingLabel == null) return;
        typingLabel.setText(on ? "LYRA is typing..." : "");
        typingLabel.setVisible(on);
    }

    private void startNewChat() {
        chatMessagesBox.getChildren().clear();
        chatMemory.clear();

        if (chatbotSourcesListBox != null) {
            chatbotSourcesListBox.getChildren().clear();
            Label placeholder = new Label("• (No sources yet)");
            placeholder.getStyleClass().add("info-tip");
            chatbotSourcesListBox.getChildren().add(placeholder);
        }

        addChatBubble("Hi! I’m LYRA. How can I help you today? 🙂", false);
    }

    private void addBotBubbleWithRating(String userMsg, RagResult result) {
        String bot = result.answer();

        Label msg = new Label(bot);
        msg.setWrapText(true);
        msg.setMaxWidth(520);
        msg.getStyleClass().add("bubble-bot");

        HBox rateRow = new HBox(8);
        rateRow.setAlignment(Pos.CENTER_LEFT);

        Button upBtn = new Button("👍");
        Button downBtn = new Button("👎");
        upBtn.getStyleClass().add("rate-btn");
        downBtn.getStyleClass().add("rate-btn");

        Label status = new Label("");
        status.getStyleClass().add("rate-status");

        upBtn.setOnAction(e -> {
            pipeline.getEvalStore().add(new EvalRecord(
                    userMsg,
                    result.rewrites(),
                    bot,
                    result.hits(),
                    "Correct",
                    ""
            ));
            status.setText("Saved ✅");
            upBtn.setDisable(true);
            downBtn.setDisable(true);
        });

        downBtn.setOnAction(e -> {
            TextInputDialog d = new TextInputDialog();
            d.setTitle("Feedback");
            d.setHeaderText("What was wrong or missing?");
            d.setContentText("Notes:");

            final String notes = d.showAndWait().orElse("").trim();

            pipeline.getEvalStore().add(new EvalRecord(
                    userMsg,
                    result.rewrites(),
                    bot,
                    result.hits(),
                    "Incorrect",
                    notes
            ));

            status.setText("Saved ✅");
            upBtn.setDisable(true);
            downBtn.setDisable(true);
        });

        rateRow.getChildren().addAll(upBtn, downBtn, status);

        VBox bubbleBlock = new VBox(6, msg, rateRow);

        HBox row = new HBox(bubbleBlock);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setPadding(new Insets(2, 0, 2, 0));

        chatMessagesBox.getChildren().add(row);
        javafx.application.Platform.runLater(() -> chatScroll.setVvalue(1.0));
    }

    private void updateChatbotSourcesUsed(java.util.List<RetrievalHit> hits) {
        if (chatbotSourcesListBox == null) return;

        chatbotSourcesListBox.getChildren().clear();

        if (hits == null || hits.isEmpty()) {
            Label none = new Label("• (No sources)");
            none.getStyleClass().add("info-tip");
            chatbotSourcesListBox.getChildren().add(none);
            return;
        }

        java.util.LinkedHashSet<String> unique = new java.util.LinkedHashSet<>();
        for (RetrievalHit h : hits) {
            String pretty = prettySourceName(h.path());
            unique.add(pretty);
            if (unique.size() >= 5) break;
        }

        for (String name : unique) {
            Label item = new Label("• " + name);
            item.getStyleClass().add("info-tip");
            chatbotSourcesListBox.getChildren().add(item);
        }
    }

    private String prettySourceName(String path) {
        if (path == null || path.isBlank()) return "Unknown source";

        String file = path.replace("\\", "/");
        int idx = file.lastIndexOf("/");
        if (idx >= 0) file = file.substring(idx + 1);

        int dot = file.lastIndexOf(".");
        if (dot > 0) file = file.substring(0, dot);

        file = file.replace("_", " ").replace("-", " ").trim();
        return file.isEmpty() ? "Untitled" : file;
    }

    // =======================
    // MISC
    // =======================
    private void showInfo(String msg) {
        Alert a = new Alert(Alert.AlertType.INFORMATION, msg, ButtonType.OK);
        a.showAndWait();
    }

    public static void main(String[] args) {
        launch();
    }
}
