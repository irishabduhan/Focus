package com.aegis.app.data.persistence;

import android.database.Cursor;
import android.os.CancellationSignal;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.CoroutinesRoom;
import androidx.room.EntityInsertionAdapter;
import androidx.room.RoomDatabase;
import androidx.room.RoomSQLiteQuery;
import androidx.room.SharedSQLiteStatement;
import androidx.room.util.CursorUtil;
import androidx.room.util.DBUtil;
import androidx.sqlite.db.SupportSQLiteStatement;
import java.lang.Class;
import java.lang.Exception;
import java.lang.Object;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import javax.annotation.processing.Generated;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import kotlinx.coroutines.flow.Flow;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class CommittedScheduleDao_Impl implements CommittedScheduleDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<CommittedScheduleEntity> __insertionAdapterOfCommittedScheduleEntity;

  private final SharedSQLiteStatement __preparedStmtOfDeleteByPackage;

  private final SharedSQLiteStatement __preparedStmtOfDeleteAll;

  public CommittedScheduleDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfCommittedScheduleEntity = new EntityInsertionAdapter<CommittedScheduleEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR REPLACE INTO `committed_schedules` (`packageName`,`appName`,`allowedWindowsJson`,`activationTimeMillis`,`activationElapsedRealtime`,`expiryTimeMillis`,`lastValidatedElapsedRealtime`) VALUES (?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final CommittedScheduleEntity entity) {
        statement.bindString(1, entity.getPackageName());
        statement.bindString(2, entity.getAppName());
        statement.bindString(3, entity.getAllowedWindowsJson());
        statement.bindLong(4, entity.getActivationTimeMillis());
        statement.bindLong(5, entity.getActivationElapsedRealtime());
        statement.bindLong(6, entity.getExpiryTimeMillis());
        statement.bindLong(7, entity.getLastValidatedElapsedRealtime());
      }
    };
    this.__preparedStmtOfDeleteByPackage = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM committed_schedules WHERE packageName = ?";
        return _query;
      }
    };
    this.__preparedStmtOfDeleteAll = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM committed_schedules";
        return _query;
      }
    };
  }

  @Override
  public Object insert(final CommittedScheduleEntity schedule,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfCommittedScheduleEntity.insert(schedule);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object insertAll(final List<CommittedScheduleEntity> schedules,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfCommittedScheduleEntity.insert(schedules);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object deleteByPackage(final String packageName,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfDeleteByPackage.acquire();
        int _argIndex = 1;
        _stmt.bindString(_argIndex, packageName);
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfDeleteByPackage.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object deleteAll(final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfDeleteAll.acquire();
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfDeleteAll.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Flow<List<CommittedScheduleEntity>> getAllCommittedSchedules() {
    final String _sql = "SELECT * FROM committed_schedules ORDER BY appName ASC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"committed_schedules"}, new Callable<List<CommittedScheduleEntity>>() {
      @Override
      @NonNull
      public List<CommittedScheduleEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfPackageName = CursorUtil.getColumnIndexOrThrow(_cursor, "packageName");
          final int _cursorIndexOfAppName = CursorUtil.getColumnIndexOrThrow(_cursor, "appName");
          final int _cursorIndexOfAllowedWindowsJson = CursorUtil.getColumnIndexOrThrow(_cursor, "allowedWindowsJson");
          final int _cursorIndexOfActivationTimeMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "activationTimeMillis");
          final int _cursorIndexOfActivationElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "activationElapsedRealtime");
          final int _cursorIndexOfExpiryTimeMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "expiryTimeMillis");
          final int _cursorIndexOfLastValidatedElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "lastValidatedElapsedRealtime");
          final List<CommittedScheduleEntity> _result = new ArrayList<CommittedScheduleEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final CommittedScheduleEntity _item;
            final String _tmpPackageName;
            _tmpPackageName = _cursor.getString(_cursorIndexOfPackageName);
            final String _tmpAppName;
            _tmpAppName = _cursor.getString(_cursorIndexOfAppName);
            final String _tmpAllowedWindowsJson;
            _tmpAllowedWindowsJson = _cursor.getString(_cursorIndexOfAllowedWindowsJson);
            final long _tmpActivationTimeMillis;
            _tmpActivationTimeMillis = _cursor.getLong(_cursorIndexOfActivationTimeMillis);
            final long _tmpActivationElapsedRealtime;
            _tmpActivationElapsedRealtime = _cursor.getLong(_cursorIndexOfActivationElapsedRealtime);
            final long _tmpExpiryTimeMillis;
            _tmpExpiryTimeMillis = _cursor.getLong(_cursorIndexOfExpiryTimeMillis);
            final long _tmpLastValidatedElapsedRealtime;
            _tmpLastValidatedElapsedRealtime = _cursor.getLong(_cursorIndexOfLastValidatedElapsedRealtime);
            _item = new CommittedScheduleEntity(_tmpPackageName,_tmpAppName,_tmpAllowedWindowsJson,_tmpActivationTimeMillis,_tmpActivationElapsedRealtime,_tmpExpiryTimeMillis,_tmpLastValidatedElapsedRealtime);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Object getAllCommittedSchedulesList(
      final Continuation<? super List<CommittedScheduleEntity>> $completion) {
    final String _sql = "SELECT * FROM committed_schedules";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<CommittedScheduleEntity>>() {
      @Override
      @NonNull
      public List<CommittedScheduleEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfPackageName = CursorUtil.getColumnIndexOrThrow(_cursor, "packageName");
          final int _cursorIndexOfAppName = CursorUtil.getColumnIndexOrThrow(_cursor, "appName");
          final int _cursorIndexOfAllowedWindowsJson = CursorUtil.getColumnIndexOrThrow(_cursor, "allowedWindowsJson");
          final int _cursorIndexOfActivationTimeMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "activationTimeMillis");
          final int _cursorIndexOfActivationElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "activationElapsedRealtime");
          final int _cursorIndexOfExpiryTimeMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "expiryTimeMillis");
          final int _cursorIndexOfLastValidatedElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "lastValidatedElapsedRealtime");
          final List<CommittedScheduleEntity> _result = new ArrayList<CommittedScheduleEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final CommittedScheduleEntity _item;
            final String _tmpPackageName;
            _tmpPackageName = _cursor.getString(_cursorIndexOfPackageName);
            final String _tmpAppName;
            _tmpAppName = _cursor.getString(_cursorIndexOfAppName);
            final String _tmpAllowedWindowsJson;
            _tmpAllowedWindowsJson = _cursor.getString(_cursorIndexOfAllowedWindowsJson);
            final long _tmpActivationTimeMillis;
            _tmpActivationTimeMillis = _cursor.getLong(_cursorIndexOfActivationTimeMillis);
            final long _tmpActivationElapsedRealtime;
            _tmpActivationElapsedRealtime = _cursor.getLong(_cursorIndexOfActivationElapsedRealtime);
            final long _tmpExpiryTimeMillis;
            _tmpExpiryTimeMillis = _cursor.getLong(_cursorIndexOfExpiryTimeMillis);
            final long _tmpLastValidatedElapsedRealtime;
            _tmpLastValidatedElapsedRealtime = _cursor.getLong(_cursorIndexOfLastValidatedElapsedRealtime);
            _item = new CommittedScheduleEntity(_tmpPackageName,_tmpAppName,_tmpAllowedWindowsJson,_tmpActivationTimeMillis,_tmpActivationElapsedRealtime,_tmpExpiryTimeMillis,_tmpLastValidatedElapsedRealtime);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Object getCommittedSchedule(final String packageName,
      final Continuation<? super CommittedScheduleEntity> $completion) {
    final String _sql = "SELECT * FROM committed_schedules WHERE packageName = ?";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, packageName);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<CommittedScheduleEntity>() {
      @Override
      @Nullable
      public CommittedScheduleEntity call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfPackageName = CursorUtil.getColumnIndexOrThrow(_cursor, "packageName");
          final int _cursorIndexOfAppName = CursorUtil.getColumnIndexOrThrow(_cursor, "appName");
          final int _cursorIndexOfAllowedWindowsJson = CursorUtil.getColumnIndexOrThrow(_cursor, "allowedWindowsJson");
          final int _cursorIndexOfActivationTimeMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "activationTimeMillis");
          final int _cursorIndexOfActivationElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "activationElapsedRealtime");
          final int _cursorIndexOfExpiryTimeMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "expiryTimeMillis");
          final int _cursorIndexOfLastValidatedElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "lastValidatedElapsedRealtime");
          final CommittedScheduleEntity _result;
          if (_cursor.moveToFirst()) {
            final String _tmpPackageName;
            _tmpPackageName = _cursor.getString(_cursorIndexOfPackageName);
            final String _tmpAppName;
            _tmpAppName = _cursor.getString(_cursorIndexOfAppName);
            final String _tmpAllowedWindowsJson;
            _tmpAllowedWindowsJson = _cursor.getString(_cursorIndexOfAllowedWindowsJson);
            final long _tmpActivationTimeMillis;
            _tmpActivationTimeMillis = _cursor.getLong(_cursorIndexOfActivationTimeMillis);
            final long _tmpActivationElapsedRealtime;
            _tmpActivationElapsedRealtime = _cursor.getLong(_cursorIndexOfActivationElapsedRealtime);
            final long _tmpExpiryTimeMillis;
            _tmpExpiryTimeMillis = _cursor.getLong(_cursorIndexOfExpiryTimeMillis);
            final long _tmpLastValidatedElapsedRealtime;
            _tmpLastValidatedElapsedRealtime = _cursor.getLong(_cursorIndexOfLastValidatedElapsedRealtime);
            _result = new CommittedScheduleEntity(_tmpPackageName,_tmpAppName,_tmpAllowedWindowsJson,_tmpActivationTimeMillis,_tmpActivationElapsedRealtime,_tmpExpiryTimeMillis,_tmpLastValidatedElapsedRealtime);
          } else {
            _result = null;
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @NonNull
  public static List<Class<?>> getRequiredConverters() {
    return Collections.emptyList();
  }
}
