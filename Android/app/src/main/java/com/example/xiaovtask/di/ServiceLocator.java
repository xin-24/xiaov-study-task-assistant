package com.example.xiaovtask.di;

import android.content.Context;

import com.example.xiaovtask.data.local.DBHelper;
import com.example.xiaovtask.data.local.ReminderDao;
import com.example.xiaovtask.data.local.SubTaskDao;
import com.example.xiaovtask.data.local.TaskDao;
import com.example.xiaovtask.repository.LocalReminderRepository;
import com.example.xiaovtask.repository.LocalTaskRepository;
import com.example.xiaovtask.repository.ReminderRepository;
import com.example.xiaovtask.repository.TaskRepository;
import com.example.xiaovtask.service.ai.MockNoticeAnalyzer;
import com.example.xiaovtask.service.ai.NoticeAnalyzer;
import com.example.xiaovtask.service.asr.AsrService;
import com.example.xiaovtask.service.asr.MockAsrService;
import com.example.xiaovtask.service.ask.AskVService;
import com.example.xiaovtask.service.ask.LocalAskVService;
import com.example.xiaovtask.service.ocr.MockOcrService;
import com.example.xiaovtask.service.ocr.OcrService;
import com.example.xiaovtask.service.reminder.MockReminderScheduler;
import com.example.xiaovtask.service.reminder.ReminderScheduler;
import com.example.xiaovtask.util.AppExecutors;

public final class ServiceLocator {
    private static Context appContext;
    private static AppExecutors appExecutors;
    private static NoticeAnalyzer noticeAnalyzer;
    private static OcrService ocrService;
    private static AsrService asrService;
    private static AskVService askVService;
    private static ReminderScheduler reminderScheduler;
    private static DBHelper dbHelper;
    private static TaskDao taskDao;
    private static SubTaskDao subTaskDao;
    private static ReminderDao reminderDao;
    private static TaskRepository taskRepository;
    private static ReminderRepository reminderRepository;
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

    public static synchronized Context provideAppContext() {
        ensureInitialized();
        return appContext;
    }

    public static synchronized AppExecutors provideAppExecutors() {
        ensureInitialized();
        if (appExecutors == null) {
            appExecutors = new AppExecutors();
        }
        return appExecutors;
    }

    public static synchronized NoticeAnalyzer provideNoticeAnalyzer() {
        ensureInitialized();
        if (noticeAnalyzer == null) {
            noticeAnalyzer = new MockNoticeAnalyzer(provideAppExecutors());
        }
        return noticeAnalyzer;
    }

    public static synchronized OcrService provideOcrService() {
        ensureInitialized();
        if (ocrService == null) {
            ocrService = new MockOcrService(provideAppExecutors());
        }
        return ocrService;
    }

    public static synchronized AsrService provideAsrService() {
        ensureInitialized();
        if (asrService == null) {
            asrService = new MockAsrService(provideAppExecutors());
        }
        return asrService;
    }

    public static synchronized AskVService provideAskVService() {
        ensureInitialized();
        if (askVService == null) {
            askVService = new LocalAskVService(provideAppExecutors());
        }
        return askVService;
    }

    public static synchronized ReminderScheduler provideReminderScheduler() {
        ensureInitialized();
        if (reminderScheduler == null) {
            reminderScheduler = new MockReminderScheduler(provideAppExecutors());
        }
        return reminderScheduler;
    }

    public static synchronized TaskRepository provideTaskRepository() {
        ensureInitialized();
        if (taskRepository == null) {
            taskRepository = new LocalTaskRepository(
                    provideDBHelper(),
                    provideTaskDao(),
                    provideSubTaskDao(),
                    provideReminderDao(),
                    provideReminderScheduler(),
                    provideAppExecutors()
            );
        }
        return taskRepository;
    }

    public static synchronized ReminderRepository provideReminderRepository() {
        ensureInitialized();
        if (reminderRepository == null) {
            reminderRepository = new LocalReminderRepository(
                    provideDBHelper(),
                    provideReminderDao(),
                    provideAppExecutors()
            );
        }
        return reminderRepository;
    }

    private static synchronized DBHelper provideDBHelper() {
        if (dbHelper == null) {
            dbHelper = new DBHelper(provideAppContext());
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

    private static void ensureInitialized() {
        if (!initialized || appContext == null) {
            throw new IllegalStateException("ServiceLocator.init(context) must be called first");
        }
    }
}
