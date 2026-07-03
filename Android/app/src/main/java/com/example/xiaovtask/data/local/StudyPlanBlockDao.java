package com.example.xiaovtask.data.local;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.xiaovtask.model.StudyPlanBlock;

import java.util.ArrayList;
import java.util.List;

public class StudyPlanBlockDao {
    public long insertBlock(SQLiteDatabase db, StudyPlanBlock block, long now) {
        ContentValues values = new ContentValues();
        values.put("card_id", block.getCardId());
        values.put("planned_start", block.getPlannedStart());
        values.put("planned_end", block.getPlannedEnd());
        values.put("planned_minutes", block.getPlannedMinutes());
        values.put("status", block.getStatus());
        values.put("sort_order", block.getSortOrder());
        values.put("operation_id", block.getOperationId());
        values.put("created_at", now);
        values.put("updated_at", now);
        return db.insertOrThrow(DBHelper.TABLE_STUDY_PLAN_BLOCK, null, values);
    }

    public List<StudyPlanBlock> getFutureBlocksByCardId(SQLiteDatabase db, long cardId, long now) {
        return queryBlocks(
                db,
                "card_id=? AND status=? AND planned_end>?",
                new String[]{String.valueOf(cardId), StudyPlanBlock.STATUS_PLANNED, String.valueOf(now)}
        );
    }

    public List<StudyPlanBlock> getAllFutureBlocks(SQLiteDatabase db, long now) {
        return queryBlocks(
                db,
                "status=? AND planned_end>?",
                new String[]{StudyPlanBlock.STATUS_PLANNED, String.valueOf(now)}
        );
    }

    public int deleteFutureBlocksByCardId(SQLiteDatabase db, long cardId, long now) {
        return db.delete(
                DBHelper.TABLE_STUDY_PLAN_BLOCK,
                "card_id=? AND status=? AND planned_end>?",
                new String[]{String.valueOf(cardId), StudyPlanBlock.STATUS_PLANNED, String.valueOf(now)}
        );
    }

    public int deleteBlocksByCardId(SQLiteDatabase db, long cardId) {
        return db.delete(
                DBHelper.TABLE_STUDY_PLAN_BLOCK,
                "card_id=?",
                new String[]{String.valueOf(cardId)}
        );
    }

    public int deleteAll(SQLiteDatabase db) {
        return db.delete(DBHelper.TABLE_STUDY_PLAN_BLOCK, null, null);
    }

    private List<StudyPlanBlock> queryBlocks(SQLiteDatabase db, String selection, String[] args) {
        List<StudyPlanBlock> blocks = new ArrayList<>();
        try (Cursor cursor = db.query(
                DBHelper.TABLE_STUDY_PLAN_BLOCK, null, selection, args,
                null, null, "planned_start ASC, sort_order ASC"
        )) {
            while (cursor.moveToNext()) {
                blocks.add(readBlock(cursor));
            }
        }
        return blocks;
    }

    private StudyPlanBlock readBlock(Cursor cursor) {
        return new StudyPlanBlock(
                cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                cursor.getLong(cursor.getColumnIndexOrThrow("card_id")),
                cursor.getLong(cursor.getColumnIndexOrThrow("planned_start")),
                cursor.getLong(cursor.getColumnIndexOrThrow("planned_end")),
                cursor.getInt(cursor.getColumnIndexOrThrow("planned_minutes")),
                cursor.getString(cursor.getColumnIndexOrThrow("status")),
                cursor.getInt(cursor.getColumnIndexOrThrow("sort_order")),
                cursor.getString(cursor.getColumnIndexOrThrow("operation_id"))
        );
    }
}
