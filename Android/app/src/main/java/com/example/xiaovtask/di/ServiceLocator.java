package com.example.xiaovtask.di;

import android.content.Context;

import com.example.xiaovtask.data.local.ChatMessageDao;
import com.example.xiaovtask.data.local.DBHelper;
import com.example.xiaovtask.data.local.FocusSessionDao;
import com.example.xiaovtask.data.local.ReminderDao;
import com.example.xiaovtask.data.local.SubTaskDao;
import com.example.xiaovtask.data.local.StudyPlanBlockDao;
import com.example.xiaovtask.data.local.TaskDao;
import com.example.xiaovtask.data.local.TaskOperationDao;
import com.example.xiaovtask.data.local.UserProfileDao;
import com.example.xiaovtask.repository.ChatRepository;
import com.example.xiaovtask.repository.AuthRepository;
import com.example.xiaovtask.repository.DefaultAuthRepository;
import com.example.xiaovtask.repository.DataManagementRepository;
import com.example.xiaovtask.repository.FocusRepository;
import com.example.xiaovtask.repository.NoticeRepository;
import com.example.xiaovtask.repository.ReminderRepository;
import com.example.xiaovtask.repository.SqliteChatRepository;
import com.example.xiaovtask.repository.SqliteDataManagementRepository;
import com.example.xiaovtask.repository.SqliteFocusRepository;
import com.example.xiaovtask.repository.SqlitePlanningRepository;
import com.example.xiaovtask.repository.SqliteTaskRepository;
import com.example.xiaovtask.repository.SqliteReminderRepository;
import com.example.xiaovtask.repository.SqliteUserProfileRepository;
import com.example.xiaovtask.repository.PlanningRepository;
import com.example.xiaovtask.repository.ProactivePromptRepository;
import com.example.xiaovtask.repository.SqliteProactivePromptRepository;
import com.example.xiaovtask.repository.TaskRepository;
import com.example.xiaovtask.repository.UserProfileRepository;
import com.example.xiaovtask.service.ai.NoticeAnalyzer;
import com.example.xiaovtask.service.ai.RemoteNoticeAnalyzer;
import com.example.xiaovtask.service.auth.AuthHeaderProvider;
import com.example.xiaovtask.service.auth.AuthService;
import com.example.xiaovtask.service.auth.AuthSessionStore;
import com.example.xiaovtask.service.auth.RemoteAuthService;
import com.example.xiaovtask.service.ask.AskVService;
import com.example.xiaovtask.service.ask.RemoteAskVService;
import com.example.xiaovtask.service.ask.DefaultProactiveMessageGenerator;
import com.example.xiaovtask.service.ask.ProactiveMessageGenerator;
import com.example.xiaovtask.service.asr.AsrService;
import com.example.xiaovtask.service.asr.PcmVoiceRecorder;
import com.example.xiaovtask.service.asr.RemoteAsrService;
import com.example.xiaovtask.service.asr.VoiceRecorder;
import com.example.xiaovtask.service.focus.FocusTimerManager;
import com.example.xiaovtask.service.planning.PlanningAdvisor;
import com.example.xiaovtask.service.planning.LocalPlanManager;
import com.example.xiaovtask.service.planning.PlanManager;
import com.example.xiaovtask.service.planning.RuleBasedPlanningAdvisor;
import com.example.xiaovtask.service.reminder.AlarmReminderScheduler;
import com.example.xiaovtask.service.reminder.ReminderRestoreCoordinator;
import com.example.xiaovtask.service.reminder.ReminderRestorePolicy;
import com.example.xiaovtask.service.reminder.ReminderScheduler;
import com.example.xiaovtask.util.AppExecutors;
import com.example.xiaovtask.util.BackendUrlProvider;
import com.example.xiaovtask.util.TaskRiskCalculator;
import com.example.xiaovtask.util.ConflictDetector;
import com.example.xiaovtask.util.TimeSlotFinder;
import com.example.xiaovtask.util.TaskPressureCalculator;
import com.example.xiaovtask.util.FocusDurationCalculator;

public final class ServiceLocator {
    private static Context appContext;
    private static AppExecutors appExecutors;
    private static DBHelper dbHelper;
    private static TaskDao taskDao;
    private static SubTaskDao subTaskDao;
    private static ReminderDao reminderDao;
    private static FocusSessionDao focusSessionDao;
    private static ChatMessageDao chatMessageDao;
    private static UserProfileDao userProfileDao;
    private static TaskOperationDao taskOperationDao;
    private static StudyPlanBlockDao studyPlanBlockDao;
    private static TaskRepository taskRepository;
    private static FocusRepository focusRepository;
    private static PlanningRepository planningRepository;
    private static ProactivePromptRepository proactivePromptRepository;
    private static ReminderRepository reminderRepository;
    private static ChatRepository chatRepository;
    private static UserProfileRepository userProfileRepository;
    private static DataManagementRepository dataManagementRepository;
    private static NoticeAnalyzer noticeAnalyzer;
    private static NoticeRepository noticeRepository;
    private static ReminderScheduler reminderScheduler;
    private static ReminderRestoreCoordinator reminderRestoreCoordinator;
    private static AskVService askVService;
    private static AuthService authService;
    private static AuthSessionStore authSessionStore;
    private static AuthHeaderProvider authHeaderProvider;
    private static AuthRepository authRepository;
    private static BackendUrlProvider backendUrlProvider;
    private static PlanningAdvisor planningAdvisor;
    private static PlanManager planManager;
    private static ProactiveMessageGenerator proactiveMessageGenerator;
    private static FocusTimerManager focusTimerManager;
    private static VoiceRecorder voiceRecorder;
    private static AsrService asrService;
    private static boolean initialized;

    private ServiceLocator() {
    }

    public static synchronized void init(Context context) {
        if (initialized) {
            return;
        }
        appContext = context.getApplicationContext();
        initialized = true;
    }

    public static synchronized AppExecutors provideAppExecutors() {
        ensureInitialized();
        if (appExecutors == null) {
            appExecutors = new AppExecutors();
        }
        return appExecutors;
    }

    public static synchronized Context provideAppContext() {
        ensureInitialized();
        return appContext;
    }

    public static synchronized TaskRepository provideTaskRepository() {
        ensureInitialized();
        if (taskRepository == null) {
            taskRepository = new SqliteTaskRepository(
                    provideDBHelper(),
                    provideTaskDao(),
                    provideSubTaskDao(),
                    provideReminderDao(),
                    provideFocusSessionDao(),
                    provideTaskOperationDao(),
                    provideStudyPlanBlockDao(),
                    provideReminderScheduler(),
                    provideAppExecutors(),
                    new FocusDurationCalculator()
            );
        }
        return taskRepository;
    }

    public static synchronized NoticeRepository provideNoticeRepository() {
        ensureInitialized();
        if (noticeRepository == null) {
            noticeRepository = new NoticeRepository(provideNoticeAnalyzer());
        }
        return noticeRepository;
    }

    public static synchronized FocusRepository provideFocusRepository() {
        ensureInitialized();
        if (focusRepository == null) {
            focusRepository = new SqliteFocusRepository(
                    provideDBHelper(),
                    provideFocusSessionDao(),
                    provideTaskDao(),
                    provideTaskOperationDao(),
                    provideAppExecutors(),
                    new FocusDurationCalculator()
            );
        }
        return focusRepository;
    }

    public static synchronized FocusTimerManager provideFocusTimerManager() {
        ensureInitialized();
        if (focusTimerManager == null) {
            focusTimerManager = new FocusTimerManager();
        }
        return focusTimerManager;
    }

    public static synchronized PlanningRepository providePlanningRepository() {
        ensureInitialized();
        if (planningRepository == null) {
            planningRepository = new SqlitePlanningRepository(
                    provideDBHelper(),
                    provideTaskDao(),
                    provideSubTaskDao(),
                    providePlanningAdvisor(),
                    providePlanManager(),
                    provideAppExecutors()
            );
        }
        return planningRepository;
    }

    public static synchronized ProactivePromptRepository provideProactivePromptRepository() {
        ensureInitialized();
        if (proactivePromptRepository == null) {
            proactivePromptRepository = new SqliteProactivePromptRepository(
                    provideDBHelper(),
                    provideTaskDao(),
                    provideProactiveMessageGenerator(),
                    provideAppExecutors()
            );
        }
        return proactivePromptRepository;
    }

    public static synchronized ReminderScheduler provideReminderScheduler() {
        ensureInitialized();
        if (reminderScheduler == null) {
            reminderScheduler = new AlarmReminderScheduler(appContext, provideAppExecutors());
        }
        return reminderScheduler;
    }

    public static synchronized ReminderRepository provideReminderRepository() {
        ensureInitialized();
        if (reminderRepository == null) {
            reminderRepository = new SqliteReminderRepository(
                    provideDBHelper(),
                    provideReminderDao(),
                    provideAppExecutors()
            );
        }
        return reminderRepository;
    }

    public static synchronized ReminderRestoreCoordinator provideReminderRestoreCoordinator() {
        ensureInitialized();
        if (reminderRestoreCoordinator == null) {
            reminderRestoreCoordinator = new ReminderRestoreCoordinator(
                    provideReminderRepository(),
                    provideReminderScheduler(),
                    provideAppExecutors(),
                    new ReminderRestorePolicy()
            );
        }
        return reminderRestoreCoordinator;
    }

    public static synchronized AskVService provideAskVService() {
        ensureInitialized();
        if (askVService == null) {
            askVService = new RemoteAskVService(
                    provideAppExecutors(),
                    provideBackendUrlProvider(),
                    provideAuthHeaderProvider()
            );
        }
        return askVService;
    }

    public static synchronized VoiceRecorder provideVoiceRecorder() {
        ensureInitialized();
        if (voiceRecorder == null) {
            voiceRecorder = new PcmVoiceRecorder(appContext, provideAppExecutors());
        }
        return voiceRecorder;
    }

    public static synchronized AsrService provideAsrService() {
        ensureInitialized();
        if (asrService == null) {
            asrService = new RemoteAsrService(
                    appContext,
                    provideAppExecutors(),
                    provideBackendUrlProvider(),
                    provideAuthHeaderProvider()
            );
        }
        return asrService;
    }

    public static synchronized PlanningAdvisor providePlanningAdvisor() {
        ensureInitialized();
        if (planningAdvisor == null) {
            planningAdvisor = new RuleBasedPlanningAdvisor(new TaskRiskCalculator());
        }
        return planningAdvisor;
    }

    public static synchronized PlanManager providePlanManager() {
        ensureInitialized();
        if (planManager == null) {
            planManager = new LocalPlanManager(new TimeSlotFinder(), new ConflictDetector());
        }
        return planManager;
    }

    public static synchronized ProactiveMessageGenerator provideProactiveMessageGenerator() {
        ensureInitialized();
        if (proactiveMessageGenerator == null) {
            proactiveMessageGenerator = new DefaultProactiveMessageGenerator(
                    new TaskPressureCalculator()
            );
        }
        return proactiveMessageGenerator;
    }

    public static synchronized ChatRepository provideChatRepository() {
        ensureInitialized();
        if (chatRepository == null) {
            chatRepository = new SqliteChatRepository(
                    provideDBHelper(),
                    provideChatMessageDao(),
                    provideTaskDao(),
                    provideSubTaskDao(),
                    provideFocusSessionDao(),
                    provideStudyPlanBlockDao(),
                    provideUserProfileDao(),
                    provideAskVService(),
                    provideAppExecutors()
            );
        }
        return chatRepository;
    }

    public static synchronized UserProfileRepository provideUserProfileRepository() {
        ensureInitialized();
        if (userProfileRepository == null) {
            userProfileRepository = new SqliteUserProfileRepository(
                    provideDBHelper(),
                    provideUserProfileDao(),
                    provideAppExecutors()
            );
        }
        return userProfileRepository;
    }

    public static synchronized DataManagementRepository provideDataManagementRepository() {
        ensureInitialized();
        if (dataManagementRepository == null) {
            dataManagementRepository = new SqliteDataManagementRepository(
                    appContext,
                    provideDBHelper(),
                    provideTaskDao(),
                    provideSubTaskDao(),
                    provideReminderDao(),
                    provideFocusSessionDao(),
                    provideChatMessageDao(),
                    provideTaskOperationDao(),
                    provideStudyPlanBlockDao(),
                    provideReminderScheduler(),
                    provideAppExecutors()
            );
        }
        return dataManagementRepository;
    }

    public static synchronized AuthRepository provideAuthRepository() {
        ensureInitialized();
        if (authRepository == null) {
            authRepository = new DefaultAuthRepository(
                    provideAuthService(),
                    provideAuthSessionStore(),
                    provideAppExecutors()
            );
        }
        return authRepository;
    }

    private static synchronized DBHelper provideDBHelper() {
        ensureInitialized();
        if (dbHelper == null) {
            dbHelper = new DBHelper(appContext);
        }
        return dbHelper;
    }

    private static synchronized TaskDao provideTaskDao() {
        if (taskDao == null) {
            taskDao = new TaskDao();
        }
        return taskDao;
    }

    private static synchronized SubTaskDao provideSubTaskDao() {
        if (subTaskDao == null) {
            subTaskDao = new SubTaskDao();
        }
        return subTaskDao;
    }

    private static synchronized ReminderDao provideReminderDao() {
        if (reminderDao == null) {
            reminderDao = new ReminderDao();
        }
        return reminderDao;
    }

    private static synchronized FocusSessionDao provideFocusSessionDao() {
        if (focusSessionDao == null) {
            focusSessionDao = new FocusSessionDao();
        }
        return focusSessionDao;
    }

    private static synchronized TaskOperationDao provideTaskOperationDao() {
        if (taskOperationDao == null) {
            taskOperationDao = new TaskOperationDao();
        }
        return taskOperationDao;
    }

    private static synchronized StudyPlanBlockDao provideStudyPlanBlockDao() {
        if (studyPlanBlockDao == null) {
            studyPlanBlockDao = new StudyPlanBlockDao();
        }
        return studyPlanBlockDao;
    }

    private static synchronized ChatMessageDao provideChatMessageDao() {
        if (chatMessageDao == null) {
            chatMessageDao = new ChatMessageDao();
        }
        return chatMessageDao;
    }

    private static synchronized UserProfileDao provideUserProfileDao() {
        if (userProfileDao == null) {
            userProfileDao = new UserProfileDao();
        }
        return userProfileDao;
    }

    private static synchronized NoticeAnalyzer provideNoticeAnalyzer() {
        if (noticeAnalyzer == null) {
            noticeAnalyzer = new RemoteNoticeAnalyzer(
                    appContext,
                    provideAppExecutors(),
                    provideBackendUrlProvider(),
                    provideAuthHeaderProvider()
            );
        }
        return noticeAnalyzer;
    }

    private static synchronized AuthService provideAuthService() {
        if (authService == null) {
            authService = new RemoteAuthService(
                    appContext,
                    provideAppExecutors(),
                    provideBackendUrlProvider()
            );
        }
        return authService;
    }

    private static synchronized AuthSessionStore provideAuthSessionStore() {
        if (authSessionStore == null) {
            authSessionStore = new AuthSessionStore(appContext);
        }
        return authSessionStore;
    }

    private static synchronized AuthHeaderProvider provideAuthHeaderProvider() {
        if (authHeaderProvider == null) {
            authHeaderProvider = new AuthHeaderProvider(appContext, provideAuthSessionStore());
        }
        return authHeaderProvider;
    }

    private static synchronized BackendUrlProvider provideBackendUrlProvider() {
        if (backendUrlProvider == null) {
            backendUrlProvider = new BackendUrlProvider();
        }
        return backendUrlProvider;
    }

    private static void ensureInitialized() {
        if (!initialized || appContext == null) {
            throw new IllegalStateException("ServiceLocator.init(context) must be called first");
        }
    }
}
