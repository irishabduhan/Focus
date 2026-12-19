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
public final class AccessCycleDao_Impl implements AccessCycleDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<AppAccessCycleEntity> __insertionAdapterOfAppAccessCycleEntity;

  private final SharedSQLiteStatement __preparedStmtOfDelete;

  private final SharedSQLiteStatement __preparedStmtOfDeleteAll;

  public AccessCycleDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfAppAccessCycleEntity = new EntityInsertionAdapter<AppAccessCycleEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR REPLACE INTO `app_access_cycles` (`packageName`,`isEnabled`,`restrictionMode`,`currentState`,`allowedDurationMinutes`,`blockedDurationMinutes`,`modeABlockMinutes`,`modeAAllowMinutes`,`modeBAllowMinutes`,`modeBBlockMinutes`,`allowedStartMillis`,`allowedDeadlineMillis`,`allowedStartElapsedRealtime`,`cooldownStartMillis`,`cooldownDeadlineMillis`,`cooldownStartElapsedRealtime`,`lastLaunchAttemptMillis`,`lastAccessGrantMillis`,`restorePolicy`,`cycleDurationMinutes`,`cycleStartMillis`,`cycleStartElapsedRealtime`,`blockedDeadlineMillis`,`blockedStartElapsedRealtime`,`durationSeconds`,`windowStartMillis`,`windowStartElapsedRealtime`,`windowExpiryMillis`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final AppAccessCycleEntity entity) {
        statement.bindString(1, entity.getPackageName());
        final int _tmp = entity.isEnabled() ? 1 : 0;
        statement.bindLong(2, _tmp);
        statement.bindString(3, entity.getRestrictionMode());
        statement.bindString(4, entity.getCurrentState());
        statement.bindLong(5, entity.getAllowedDurationMinutes());
        statement.bindLong(6, entity.getBlockedDurationMinutes());
        statement.bindLong(7, entity.getModeABlockMinutes());
        statement.bindLong(8, entity.getModeAAllowMinutes());
        statement.bindLong(9, entity.getModeBAllowMinutes());
        statement.bindLong(10, entity.getModeBBlockMinutes());
        statement.bindLong(11, entity.getAllowedStartMillis());
        statement.bindLong(12, entity.getAllowedDeadlineMillis());
        statement.bindLong(13, entity.getAllowedStartElapsedRealtime());
        statement.bindLong(14, entity.getCooldownStartMillis());
        statement.bindLong(15, entity.getCooldownDeadlineMillis());
        statement.bindLong(16, entity.getCooldownStartElapsedRealtime());
        statement.bindLong(17, entity.getLastLaunchAttemptMillis());
        statement.bindLong(18, entity.getLastAccessGrantMillis());
        statement.bindString(19, entity.getRestorePolicy());
        statement.bindLong(20, entity.getCycleDurationMinutes());
        statement.bindLong(21, entity.getCycleStartMillis());
        statement.bindLong(22, entity.getCycleStartElapsedRealtime());
        statement.bindLong(23, entity.getBlockedDeadlineMillis());
        statement.bindLong(24, entity.getBlockedStartElapsedRealtime());
        statement.bindLong(25, entity.getDurationSeconds());
        statement.bindLong(26, entity.getWindowStartMillis());
        statement.bindLong(27, entity.getWindowStartElapsedRealtime());
        statement.bindLong(28, entity.getWindowExpiryMillis());
      }
    };
    this.__preparedStmtOfDelete = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM app_access_cycles WHERE packageName = ?";
        return _query;
      }
    };
    this.__preparedStmtOfDeleteAll = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM app_access_cycles";
        return _query;
      }
    };
  }

  @Override
  public Object insertOrUpdate(final AppAccessCycleEntity cycle,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfAppAccessCycleEntity.insert(cycle);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object insertOrUpdateAll(final List<AppAccessCycleEntity> cycles,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfAppAccessCycleEntity.insert(cycles);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object delete(final String packageName, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfDelete.acquire();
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
          __preparedStmtOfDelete.release(_stmt);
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
  public Flow<List<AppAccessCycleEntity>> getAllAccessCycles() {
    final String _sql = "SELECT * FROM app_access_cycles";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"app_access_cycles"}, new Callable<List<AppAccessCycleEntity>>() {
      @Override
      @NonNull
      public List<AppAccessCycleEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfPackageName = CursorUtil.getColumnIndexOrThrow(_cursor, "packageName");
          final int _cursorIndexOfIsEnabled = CursorUtil.getColumnIndexOrThrow(_cursor, "isEnabled");
          final int _cursorIndexOfRestrictionMode = CursorUtil.getColumnIndexOrThrow(_cursor, "restrictionMode");
          final int _cursorIndexOfCurrentState = CursorUtil.getColumnIndexOrThrow(_cursor, "currentState");
          final int _cursorIndexOfAllowedDurationMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "allowedDurationMinutes");
          final int _cursorIndexOfBlockedDurationMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "blockedDurationMinutes");
          final int _cursorIndexOfModeABlockMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "modeABlockMinutes");
          final int _cursorIndexOfModeAAllowMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "modeAAllowMinutes");
          final int _cursorIndexOfModeBAllowMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "modeBAllowMinutes");
          final int _cursorIndexOfModeBBlockMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "modeBBlockMinutes");
          final int _cursorIndexOfAllowedStartMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "allowedStartMillis");
          final int _cursorIndexOfAllowedDeadlineMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "allowedDeadlineMillis");
          final int _cursorIndexOfAllowedStartElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "allowedStartElapsedRealtime");
          final int _cursorIndexOfCooldownStartMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "cooldownStartMillis");
          final int _cursorIndexOfCooldownDeadlineMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "cooldownDeadlineMillis");
          final int _cursorIndexOfCooldownStartElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "cooldownStartElapsedRealtime");
          final int _cursorIndexOfLastLaunchAttemptMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "lastLaunchAttemptMillis");
          final int _cursorIndexOfLastAccessGrantMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "lastAccessGrantMillis");
          final int _cursorIndexOfRestorePolicy = CursorUtil.getColumnIndexOrThrow(_cursor, "restorePolicy");
          final int _cursorIndexOfCycleDurationMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "cycleDurationMinutes");
          final int _cursorIndexOfCycleStartMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "cycleStartMillis");
          final int _cursorIndexOfCycleStartElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "cycleStartElapsedRealtime");
          final int _cursorIndexOfBlockedDeadlineMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "blockedDeadlineMillis");
          final int _cursorIndexOfBlockedStartElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "blockedStartElapsedRealtime");
          final int _cursorIndexOfDurationSeconds = CursorUtil.getColumnIndexOrThrow(_cursor, "durationSeconds");
          final int _cursorIndexOfWindowStartMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "windowStartMillis");
          final int _cursorIndexOfWindowStartElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "windowStartElapsedRealtime");
          final int _cursorIndexOfWindowExpiryMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "windowExpiryMillis");
          final List<AppAccessCycleEntity> _result = new ArrayList<AppAccessCycleEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final AppAccessCycleEntity _item;
            final String _tmpPackageName;
            _tmpPackageName = _cursor.getString(_cursorIndexOfPackageName);
            final boolean _tmpIsEnabled;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfIsEnabled);
            _tmpIsEnabled = _tmp != 0;
            final String _tmpRestrictionMode;
            _tmpRestrictionMode = _cursor.getString(_cursorIndexOfRestrictionMode);
            final String _tmpCurrentState;
            _tmpCurrentState = _cursor.getString(_cursorIndexOfCurrentState);
            final int _tmpAllowedDurationMinutes;
            _tmpAllowedDurationMinutes = _cursor.getInt(_cursorIndexOfAllowedDurationMinutes);
            final int _tmpBlockedDurationMinutes;
            _tmpBlockedDurationMinutes = _cursor.getInt(_cursorIndexOfBlockedDurationMinutes);
            final int _tmpModeABlockMinutes;
            _tmpModeABlockMinutes = _cursor.getInt(_cursorIndexOfModeABlockMinutes);
            final int _tmpModeAAllowMinutes;
            _tmpModeAAllowMinutes = _cursor.getInt(_cursorIndexOfModeAAllowMinutes);
            final int _tmpModeBAllowMinutes;
            _tmpModeBAllowMinutes = _cursor.getInt(_cursorIndexOfModeBAllowMinutes);
            final int _tmpModeBBlockMinutes;
            _tmpModeBBlockMinutes = _cursor.getInt(_cursorIndexOfModeBBlockMinutes);
            final long _tmpAllowedStartMillis;
            _tmpAllowedStartMillis = _cursor.getLong(_cursorIndexOfAllowedStartMillis);
            final long _tmpAllowedDeadlineMillis;
            _tmpAllowedDeadlineMillis = _cursor.getLong(_cursorIndexOfAllowedDeadlineMillis);
            final long _tmpAllowedStartElapsedRealtime;
            _tmpAllowedStartElapsedRealtime = _cursor.getLong(_cursorIndexOfAllowedStartElapsedRealtime);
            final long _tmpCooldownStartMillis;
            _tmpCooldownStartMillis = _cursor.getLong(_cursorIndexOfCooldownStartMillis);
            final long _tmpCooldownDeadlineMillis;
            _tmpCooldownDeadlineMillis = _cursor.getLong(_cursorIndexOfCooldownDeadlineMillis);
            final long _tmpCooldownStartElapsedRealtime;
            _tmpCooldownStartElapsedRealtime = _cursor.getLong(_cursorIndexOfCooldownStartElapsedRealtime);
            final long _tmpLastLaunchAttemptMillis;
            _tmpLastLaunchAttemptMillis = _cursor.getLong(_cursorIndexOfLastLaunchAttemptMillis);
            final long _tmpLastAccessGrantMillis;
            _tmpLastAccessGrantMillis = _cursor.getLong(_cursorIndexOfLastAccessGrantMillis);
            final String _tmpRestorePolicy;
            _tmpRestorePolicy = _cursor.getString(_cursorIndexOfRestorePolicy);
            final int _tmpCycleDurationMinutes;
            _tmpCycleDurationMinutes = _cursor.getInt(_cursorIndexOfCycleDurationMinutes);
            final long _tmpCycleStartMillis;
            _tmpCycleStartMillis = _cursor.getLong(_cursorIndexOfCycleStartMillis);
            final long _tmpCycleStartElapsedRealtime;
            _tmpCycleStartElapsedRealtime = _cursor.getLong(_cursorIndexOfCycleStartElapsedRealtime);
            final long _tmpBlockedDeadlineMillis;
            _tmpBlockedDeadlineMillis = _cursor.getLong(_cursorIndexOfBlockedDeadlineMillis);
            final long _tmpBlockedStartElapsedRealtime;
            _tmpBlockedStartElapsedRealtime = _cursor.getLong(_cursorIndexOfBlockedStartElapsedRealtime);
            final long _tmpDurationSeconds;
            _tmpDurationSeconds = _cursor.getLong(_cursorIndexOfDurationSeconds);
            final long _tmpWindowStartMillis;
            _tmpWindowStartMillis = _cursor.getLong(_cursorIndexOfWindowStartMillis);
            final long _tmpWindowStartElapsedRealtime;
            _tmpWindowStartElapsedRealtime = _cursor.getLong(_cursorIndexOfWindowStartElapsedRealtime);
            final long _tmpWindowExpiryMillis;
            _tmpWindowExpiryMillis = _cursor.getLong(_cursorIndexOfWindowExpiryMillis);
            _item = new AppAccessCycleEntity(_tmpPackageName,_tmpIsEnabled,_tmpRestrictionMode,_tmpCurrentState,_tmpAllowedDurationMinutes,_tmpBlockedDurationMinutes,_tmpModeABlockMinutes,_tmpModeAAllowMinutes,_tmpModeBAllowMinutes,_tmpModeBBlockMinutes,_tmpAllowedStartMillis,_tmpAllowedDeadlineMillis,_tmpAllowedStartElapsedRealtime,_tmpCooldownStartMillis,_tmpCooldownDeadlineMillis,_tmpCooldownStartElapsedRealtime,_tmpLastLaunchAttemptMillis,_tmpLastAccessGrantMillis,_tmpRestorePolicy,_tmpCycleDurationMinutes,_tmpCycleStartMillis,_tmpCycleStartElapsedRealtime,_tmpBlockedDeadlineMillis,_tmpBlockedStartElapsedRealtime,_tmpDurationSeconds,_tmpWindowStartMillis,_tmpWindowStartElapsedRealtime,_tmpWindowExpiryMillis);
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
  public Object getAllAccessCyclesList(
      final Continuation<? super List<AppAccessCycleEntity>> $completion) {
    final String _sql = "SELECT * FROM app_access_cycles";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<AppAccessCycleEntity>>() {
      @Override
      @NonNull
      public List<AppAccessCycleEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfPackageName = CursorUtil.getColumnIndexOrThrow(_cursor, "packageName");
          final int _cursorIndexOfIsEnabled = CursorUtil.getColumnIndexOrThrow(_cursor, "isEnabled");
          final int _cursorIndexOfRestrictionMode = CursorUtil.getColumnIndexOrThrow(_cursor, "restrictionMode");
          final int _cursorIndexOfCurrentState = CursorUtil.getColumnIndexOrThrow(_cursor, "currentState");
          final int _cursorIndexOfAllowedDurationMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "allowedDurationMinutes");
          final int _cursorIndexOfBlockedDurationMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "blockedDurationMinutes");
          final int _cursorIndexOfModeABlockMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "modeABlockMinutes");
          final int _cursorIndexOfModeAAllowMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "modeAAllowMinutes");
          final int _cursorIndexOfModeBAllowMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "modeBAllowMinutes");
          final int _cursorIndexOfModeBBlockMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "modeBBlockMinutes");
          final int _cursorIndexOfAllowedStartMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "allowedStartMillis");
          final int _cursorIndexOfAllowedDeadlineMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "allowedDeadlineMillis");
          final int _cursorIndexOfAllowedStartElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "allowedStartElapsedRealtime");
          final int _cursorIndexOfCooldownStartMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "cooldownStartMillis");
          final int _cursorIndexOfCooldownDeadlineMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "cooldownDeadlineMillis");
          final int _cursorIndexOfCooldownStartElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "cooldownStartElapsedRealtime");
          final int _cursorIndexOfLastLaunchAttemptMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "lastLaunchAttemptMillis");
          final int _cursorIndexOfLastAccessGrantMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "lastAccessGrantMillis");
          final int _cursorIndexOfRestorePolicy = CursorUtil.getColumnIndexOrThrow(_cursor, "restorePolicy");
          final int _cursorIndexOfCycleDurationMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "cycleDurationMinutes");
          final int _cursorIndexOfCycleStartMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "cycleStartMillis");
          final int _cursorIndexOfCycleStartElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "cycleStartElapsedRealtime");
          final int _cursorIndexOfBlockedDeadlineMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "blockedDeadlineMillis");
          final int _cursorIndexOfBlockedStartElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "blockedStartElapsedRealtime");
          final int _cursorIndexOfDurationSeconds = CursorUtil.getColumnIndexOrThrow(_cursor, "durationSeconds");
          final int _cursorIndexOfWindowStartMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "windowStartMillis");
          final int _cursorIndexOfWindowStartElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "windowStartElapsedRealtime");
          final int _cursorIndexOfWindowExpiryMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "windowExpiryMillis");
          final List<AppAccessCycleEntity> _result = new ArrayList<AppAccessCycleEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final AppAccessCycleEntity _item;
            final String _tmpPackageName;
            _tmpPackageName = _cursor.getString(_cursorIndexOfPackageName);
            final boolean _tmpIsEnabled;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfIsEnabled);
            _tmpIsEnabled = _tmp != 0;
            final String _tmpRestrictionMode;
            _tmpRestrictionMode = _cursor.getString(_cursorIndexOfRestrictionMode);
            final String _tmpCurrentState;
            _tmpCurrentState = _cursor.getString(_cursorIndexOfCurrentState);
            final int _tmpAllowedDurationMinutes;
            _tmpAllowedDurationMinutes = _cursor.getInt(_cursorIndexOfAllowedDurationMinutes);
            final int _tmpBlockedDurationMinutes;
            _tmpBlockedDurationMinutes = _cursor.getInt(_cursorIndexOfBlockedDurationMinutes);
            final int _tmpModeABlockMinutes;
            _tmpModeABlockMinutes = _cursor.getInt(_cursorIndexOfModeABlockMinutes);
            final int _tmpModeAAllowMinutes;
            _tmpModeAAllowMinutes = _cursor.getInt(_cursorIndexOfModeAAllowMinutes);
            final int _tmpModeBAllowMinutes;
            _tmpModeBAllowMinutes = _cursor.getInt(_cursorIndexOfModeBAllowMinutes);
            final int _tmpModeBBlockMinutes;
            _tmpModeBBlockMinutes = _cursor.getInt(_cursorIndexOfModeBBlockMinutes);
            final long _tmpAllowedStartMillis;
            _tmpAllowedStartMillis = _cursor.getLong(_cursorIndexOfAllowedStartMillis);
            final long _tmpAllowedDeadlineMillis;
            _tmpAllowedDeadlineMillis = _cursor.getLong(_cursorIndexOfAllowedDeadlineMillis);
            final long _tmpAllowedStartElapsedRealtime;
            _tmpAllowedStartElapsedRealtime = _cursor.getLong(_cursorIndexOfAllowedStartElapsedRealtime);
            final long _tmpCooldownStartMillis;
            _tmpCooldownStartMillis = _cursor.getLong(_cursorIndexOfCooldownStartMillis);
            final long _tmpCooldownDeadlineMillis;
            _tmpCooldownDeadlineMillis = _cursor.getLong(_cursorIndexOfCooldownDeadlineMillis);
            final long _tmpCooldownStartElapsedRealtime;
            _tmpCooldownStartElapsedRealtime = _cursor.getLong(_cursorIndexOfCooldownStartElapsedRealtime);
            final long _tmpLastLaunchAttemptMillis;
            _tmpLastLaunchAttemptMillis = _cursor.getLong(_cursorIndexOfLastLaunchAttemptMillis);
            final long _tmpLastAccessGrantMillis;
            _tmpLastAccessGrantMillis = _cursor.getLong(_cursorIndexOfLastAccessGrantMillis);
            final String _tmpRestorePolicy;
            _tmpRestorePolicy = _cursor.getString(_cursorIndexOfRestorePolicy);
            final int _tmpCycleDurationMinutes;
            _tmpCycleDurationMinutes = _cursor.getInt(_cursorIndexOfCycleDurationMinutes);
            final long _tmpCycleStartMillis;
            _tmpCycleStartMillis = _cursor.getLong(_cursorIndexOfCycleStartMillis);
            final long _tmpCycleStartElapsedRealtime;
            _tmpCycleStartElapsedRealtime = _cursor.getLong(_cursorIndexOfCycleStartElapsedRealtime);
            final long _tmpBlockedDeadlineMillis;
            _tmpBlockedDeadlineMillis = _cursor.getLong(_cursorIndexOfBlockedDeadlineMillis);
            final long _tmpBlockedStartElapsedRealtime;
            _tmpBlockedStartElapsedRealtime = _cursor.getLong(_cursorIndexOfBlockedStartElapsedRealtime);
            final long _tmpDurationSeconds;
            _tmpDurationSeconds = _cursor.getLong(_cursorIndexOfDurationSeconds);
            final long _tmpWindowStartMillis;
            _tmpWindowStartMillis = _cursor.getLong(_cursorIndexOfWindowStartMillis);
            final long _tmpWindowStartElapsedRealtime;
            _tmpWindowStartElapsedRealtime = _cursor.getLong(_cursorIndexOfWindowStartElapsedRealtime);
            final long _tmpWindowExpiryMillis;
            _tmpWindowExpiryMillis = _cursor.getLong(_cursorIndexOfWindowExpiryMillis);
            _item = new AppAccessCycleEntity(_tmpPackageName,_tmpIsEnabled,_tmpRestrictionMode,_tmpCurrentState,_tmpAllowedDurationMinutes,_tmpBlockedDurationMinutes,_tmpModeABlockMinutes,_tmpModeAAllowMinutes,_tmpModeBAllowMinutes,_tmpModeBBlockMinutes,_tmpAllowedStartMillis,_tmpAllowedDeadlineMillis,_tmpAllowedStartElapsedRealtime,_tmpCooldownStartMillis,_tmpCooldownDeadlineMillis,_tmpCooldownStartElapsedRealtime,_tmpLastLaunchAttemptMillis,_tmpLastAccessGrantMillis,_tmpRestorePolicy,_tmpCycleDurationMinutes,_tmpCycleStartMillis,_tmpCycleStartElapsedRealtime,_tmpBlockedDeadlineMillis,_tmpBlockedStartElapsedRealtime,_tmpDurationSeconds,_tmpWindowStartMillis,_tmpWindowStartElapsedRealtime,_tmpWindowExpiryMillis);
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
  public Flow<AppAccessCycleEntity> getAccessCycleFlow(final String packageName) {
    final String _sql = "SELECT * FROM app_access_cycles WHERE packageName = ?";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, packageName);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"app_access_cycles"}, new Callable<AppAccessCycleEntity>() {
      @Override
      @Nullable
      public AppAccessCycleEntity call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfPackageName = CursorUtil.getColumnIndexOrThrow(_cursor, "packageName");
          final int _cursorIndexOfIsEnabled = CursorUtil.getColumnIndexOrThrow(_cursor, "isEnabled");
          final int _cursorIndexOfRestrictionMode = CursorUtil.getColumnIndexOrThrow(_cursor, "restrictionMode");
          final int _cursorIndexOfCurrentState = CursorUtil.getColumnIndexOrThrow(_cursor, "currentState");
          final int _cursorIndexOfAllowedDurationMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "allowedDurationMinutes");
          final int _cursorIndexOfBlockedDurationMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "blockedDurationMinutes");
          final int _cursorIndexOfModeABlockMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "modeABlockMinutes");
          final int _cursorIndexOfModeAAllowMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "modeAAllowMinutes");
          final int _cursorIndexOfModeBAllowMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "modeBAllowMinutes");
          final int _cursorIndexOfModeBBlockMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "modeBBlockMinutes");
          final int _cursorIndexOfAllowedStartMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "allowedStartMillis");
          final int _cursorIndexOfAllowedDeadlineMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "allowedDeadlineMillis");
          final int _cursorIndexOfAllowedStartElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "allowedStartElapsedRealtime");
          final int _cursorIndexOfCooldownStartMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "cooldownStartMillis");
          final int _cursorIndexOfCooldownDeadlineMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "cooldownDeadlineMillis");
          final int _cursorIndexOfCooldownStartElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "cooldownStartElapsedRealtime");
          final int _cursorIndexOfLastLaunchAttemptMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "lastLaunchAttemptMillis");
          final int _cursorIndexOfLastAccessGrantMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "lastAccessGrantMillis");
          final int _cursorIndexOfRestorePolicy = CursorUtil.getColumnIndexOrThrow(_cursor, "restorePolicy");
          final int _cursorIndexOfCycleDurationMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "cycleDurationMinutes");
          final int _cursorIndexOfCycleStartMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "cycleStartMillis");
          final int _cursorIndexOfCycleStartElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "cycleStartElapsedRealtime");
          final int _cursorIndexOfBlockedDeadlineMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "blockedDeadlineMillis");
          final int _cursorIndexOfBlockedStartElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "blockedStartElapsedRealtime");
          final int _cursorIndexOfDurationSeconds = CursorUtil.getColumnIndexOrThrow(_cursor, "durationSeconds");
          final int _cursorIndexOfWindowStartMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "windowStartMillis");
          final int _cursorIndexOfWindowStartElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "windowStartElapsedRealtime");
          final int _cursorIndexOfWindowExpiryMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "windowExpiryMillis");
          final AppAccessCycleEntity _result;
          if (_cursor.moveToFirst()) {
            final String _tmpPackageName;
            _tmpPackageName = _cursor.getString(_cursorIndexOfPackageName);
            final boolean _tmpIsEnabled;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfIsEnabled);
            _tmpIsEnabled = _tmp != 0;
            final String _tmpRestrictionMode;
            _tmpRestrictionMode = _cursor.getString(_cursorIndexOfRestrictionMode);
            final String _tmpCurrentState;
            _tmpCurrentState = _cursor.getString(_cursorIndexOfCurrentState);
            final int _tmpAllowedDurationMinutes;
            _tmpAllowedDurationMinutes = _cursor.getInt(_cursorIndexOfAllowedDurationMinutes);
            final int _tmpBlockedDurationMinutes;
            _tmpBlockedDurationMinutes = _cursor.getInt(_cursorIndexOfBlockedDurationMinutes);
            final int _tmpModeABlockMinutes;
            _tmpModeABlockMinutes = _cursor.getInt(_cursorIndexOfModeABlockMinutes);
            final int _tmpModeAAllowMinutes;
            _tmpModeAAllowMinutes = _cursor.getInt(_cursorIndexOfModeAAllowMinutes);
            final int _tmpModeBAllowMinutes;
            _tmpModeBAllowMinutes = _cursor.getInt(_cursorIndexOfModeBAllowMinutes);
            final int _tmpModeBBlockMinutes;
            _tmpModeBBlockMinutes = _cursor.getInt(_cursorIndexOfModeBBlockMinutes);
            final long _tmpAllowedStartMillis;
            _tmpAllowedStartMillis = _cursor.getLong(_cursorIndexOfAllowedStartMillis);
            final long _tmpAllowedDeadlineMillis;
            _tmpAllowedDeadlineMillis = _cursor.getLong(_cursorIndexOfAllowedDeadlineMillis);
            final long _tmpAllowedStartElapsedRealtime;
            _tmpAllowedStartElapsedRealtime = _cursor.getLong(_cursorIndexOfAllowedStartElapsedRealtime);
            final long _tmpCooldownStartMillis;
            _tmpCooldownStartMillis = _cursor.getLong(_cursorIndexOfCooldownStartMillis);
            final long _tmpCooldownDeadlineMillis;
            _tmpCooldownDeadlineMillis = _cursor.getLong(_cursorIndexOfCooldownDeadlineMillis);
            final long _tmpCooldownStartElapsedRealtime;
            _tmpCooldownStartElapsedRealtime = _cursor.getLong(_cursorIndexOfCooldownStartElapsedRealtime);
            final long _tmpLastLaunchAttemptMillis;
            _tmpLastLaunchAttemptMillis = _cursor.getLong(_cursorIndexOfLastLaunchAttemptMillis);
            final long _tmpLastAccessGrantMillis;
            _tmpLastAccessGrantMillis = _cursor.getLong(_cursorIndexOfLastAccessGrantMillis);
            final String _tmpRestorePolicy;
            _tmpRestorePolicy = _cursor.getString(_cursorIndexOfRestorePolicy);
            final int _tmpCycleDurationMinutes;
            _tmpCycleDurationMinutes = _cursor.getInt(_cursorIndexOfCycleDurationMinutes);
            final long _tmpCycleStartMillis;
            _tmpCycleStartMillis = _cursor.getLong(_cursorIndexOfCycleStartMillis);
            final long _tmpCycleStartElapsedRealtime;
            _tmpCycleStartElapsedRealtime = _cursor.getLong(_cursorIndexOfCycleStartElapsedRealtime);
            final long _tmpBlockedDeadlineMillis;
            _tmpBlockedDeadlineMillis = _cursor.getLong(_cursorIndexOfBlockedDeadlineMillis);
            final long _tmpBlockedStartElapsedRealtime;
            _tmpBlockedStartElapsedRealtime = _cursor.getLong(_cursorIndexOfBlockedStartElapsedRealtime);
            final long _tmpDurationSeconds;
            _tmpDurationSeconds = _cursor.getLong(_cursorIndexOfDurationSeconds);
            final long _tmpWindowStartMillis;
            _tmpWindowStartMillis = _cursor.getLong(_cursorIndexOfWindowStartMillis);
            final long _tmpWindowStartElapsedRealtime;
            _tmpWindowStartElapsedRealtime = _cursor.getLong(_cursorIndexOfWindowStartElapsedRealtime);
            final long _tmpWindowExpiryMillis;
            _tmpWindowExpiryMillis = _cursor.getLong(_cursorIndexOfWindowExpiryMillis);
            _result = new AppAccessCycleEntity(_tmpPackageName,_tmpIsEnabled,_tmpRestrictionMode,_tmpCurrentState,_tmpAllowedDurationMinutes,_tmpBlockedDurationMinutes,_tmpModeABlockMinutes,_tmpModeAAllowMinutes,_tmpModeBAllowMinutes,_tmpModeBBlockMinutes,_tmpAllowedStartMillis,_tmpAllowedDeadlineMillis,_tmpAllowedStartElapsedRealtime,_tmpCooldownStartMillis,_tmpCooldownDeadlineMillis,_tmpCooldownStartElapsedRealtime,_tmpLastLaunchAttemptMillis,_tmpLastAccessGrantMillis,_tmpRestorePolicy,_tmpCycleDurationMinutes,_tmpCycleStartMillis,_tmpCycleStartElapsedRealtime,_tmpBlockedDeadlineMillis,_tmpBlockedStartElapsedRealtime,_tmpDurationSeconds,_tmpWindowStartMillis,_tmpWindowStartElapsedRealtime,_tmpWindowExpiryMillis);
          } else {
            _result = null;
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
  public Object getAccessCycle(final String packageName,
      final Continuation<? super AppAccessCycleEntity> $completion) {
    final String _sql = "SELECT * FROM app_access_cycles WHERE packageName = ?";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, packageName);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<AppAccessCycleEntity>() {
      @Override
      @Nullable
      public AppAccessCycleEntity call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfPackageName = CursorUtil.getColumnIndexOrThrow(_cursor, "packageName");
          final int _cursorIndexOfIsEnabled = CursorUtil.getColumnIndexOrThrow(_cursor, "isEnabled");
          final int _cursorIndexOfRestrictionMode = CursorUtil.getColumnIndexOrThrow(_cursor, "restrictionMode");
          final int _cursorIndexOfCurrentState = CursorUtil.getColumnIndexOrThrow(_cursor, "currentState");
          final int _cursorIndexOfAllowedDurationMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "allowedDurationMinutes");
          final int _cursorIndexOfBlockedDurationMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "blockedDurationMinutes");
          final int _cursorIndexOfModeABlockMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "modeABlockMinutes");
          final int _cursorIndexOfModeAAllowMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "modeAAllowMinutes");
          final int _cursorIndexOfModeBAllowMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "modeBAllowMinutes");
          final int _cursorIndexOfModeBBlockMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "modeBBlockMinutes");
          final int _cursorIndexOfAllowedStartMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "allowedStartMillis");
          final int _cursorIndexOfAllowedDeadlineMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "allowedDeadlineMillis");
          final int _cursorIndexOfAllowedStartElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "allowedStartElapsedRealtime");
          final int _cursorIndexOfCooldownStartMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "cooldownStartMillis");
          final int _cursorIndexOfCooldownDeadlineMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "cooldownDeadlineMillis");
          final int _cursorIndexOfCooldownStartElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "cooldownStartElapsedRealtime");
          final int _cursorIndexOfLastLaunchAttemptMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "lastLaunchAttemptMillis");
          final int _cursorIndexOfLastAccessGrantMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "lastAccessGrantMillis");
          final int _cursorIndexOfRestorePolicy = CursorUtil.getColumnIndexOrThrow(_cursor, "restorePolicy");
          final int _cursorIndexOfCycleDurationMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "cycleDurationMinutes");
          final int _cursorIndexOfCycleStartMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "cycleStartMillis");
          final int _cursorIndexOfCycleStartElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "cycleStartElapsedRealtime");
          final int _cursorIndexOfBlockedDeadlineMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "blockedDeadlineMillis");
          final int _cursorIndexOfBlockedStartElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "blockedStartElapsedRealtime");
          final int _cursorIndexOfDurationSeconds = CursorUtil.getColumnIndexOrThrow(_cursor, "durationSeconds");
          final int _cursorIndexOfWindowStartMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "windowStartMillis");
          final int _cursorIndexOfWindowStartElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "windowStartElapsedRealtime");
          final int _cursorIndexOfWindowExpiryMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "windowExpiryMillis");
          final AppAccessCycleEntity _result;
          if (_cursor.moveToFirst()) {
            final String _tmpPackageName;
            _tmpPackageName = _cursor.getString(_cursorIndexOfPackageName);
            final boolean _tmpIsEnabled;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfIsEnabled);
            _tmpIsEnabled = _tmp != 0;
            final String _tmpRestrictionMode;
            _tmpRestrictionMode = _cursor.getString(_cursorIndexOfRestrictionMode);
            final String _tmpCurrentState;
            _tmpCurrentState = _cursor.getString(_cursorIndexOfCurrentState);
            final int _tmpAllowedDurationMinutes;
            _tmpAllowedDurationMinutes = _cursor.getInt(_cursorIndexOfAllowedDurationMinutes);
            final int _tmpBlockedDurationMinutes;
            _tmpBlockedDurationMinutes = _cursor.getInt(_cursorIndexOfBlockedDurationMinutes);
            final int _tmpModeABlockMinutes;
            _tmpModeABlockMinutes = _cursor.getInt(_cursorIndexOfModeABlockMinutes);
            final int _tmpModeAAllowMinutes;
            _tmpModeAAllowMinutes = _cursor.getInt(_cursorIndexOfModeAAllowMinutes);
            final int _tmpModeBAllowMinutes;
            _tmpModeBAllowMinutes = _cursor.getInt(_cursorIndexOfModeBAllowMinutes);
            final int _tmpModeBBlockMinutes;
            _tmpModeBBlockMinutes = _cursor.getInt(_cursorIndexOfModeBBlockMinutes);
            final long _tmpAllowedStartMillis;
            _tmpAllowedStartMillis = _cursor.getLong(_cursorIndexOfAllowedStartMillis);
            final long _tmpAllowedDeadlineMillis;
            _tmpAllowedDeadlineMillis = _cursor.getLong(_cursorIndexOfAllowedDeadlineMillis);
            final long _tmpAllowedStartElapsedRealtime;
            _tmpAllowedStartElapsedRealtime = _cursor.getLong(_cursorIndexOfAllowedStartElapsedRealtime);
            final long _tmpCooldownStartMillis;
            _tmpCooldownStartMillis = _cursor.getLong(_cursorIndexOfCooldownStartMillis);
            final long _tmpCooldownDeadlineMillis;
            _tmpCooldownDeadlineMillis = _cursor.getLong(_cursorIndexOfCooldownDeadlineMillis);
            final long _tmpCooldownStartElapsedRealtime;
            _tmpCooldownStartElapsedRealtime = _cursor.getLong(_cursorIndexOfCooldownStartElapsedRealtime);
            final long _tmpLastLaunchAttemptMillis;
            _tmpLastLaunchAttemptMillis = _cursor.getLong(_cursorIndexOfLastLaunchAttemptMillis);
            final long _tmpLastAccessGrantMillis;
            _tmpLastAccessGrantMillis = _cursor.getLong(_cursorIndexOfLastAccessGrantMillis);
            final String _tmpRestorePolicy;
            _tmpRestorePolicy = _cursor.getString(_cursorIndexOfRestorePolicy);
            final int _tmpCycleDurationMinutes;
            _tmpCycleDurationMinutes = _cursor.getInt(_cursorIndexOfCycleDurationMinutes);
            final long _tmpCycleStartMillis;
            _tmpCycleStartMillis = _cursor.getLong(_cursorIndexOfCycleStartMillis);
            final long _tmpCycleStartElapsedRealtime;
            _tmpCycleStartElapsedRealtime = _cursor.getLong(_cursorIndexOfCycleStartElapsedRealtime);
            final long _tmpBlockedDeadlineMillis;
            _tmpBlockedDeadlineMillis = _cursor.getLong(_cursorIndexOfBlockedDeadlineMillis);
            final long _tmpBlockedStartElapsedRealtime;
            _tmpBlockedStartElapsedRealtime = _cursor.getLong(_cursorIndexOfBlockedStartElapsedRealtime);
            final long _tmpDurationSeconds;
            _tmpDurationSeconds = _cursor.getLong(_cursorIndexOfDurationSeconds);
            final long _tmpWindowStartMillis;
            _tmpWindowStartMillis = _cursor.getLong(_cursorIndexOfWindowStartMillis);
            final long _tmpWindowStartElapsedRealtime;
            _tmpWindowStartElapsedRealtime = _cursor.getLong(_cursorIndexOfWindowStartElapsedRealtime);
            final long _tmpWindowExpiryMillis;
            _tmpWindowExpiryMillis = _cursor.getLong(_cursorIndexOfWindowExpiryMillis);
            _result = new AppAccessCycleEntity(_tmpPackageName,_tmpIsEnabled,_tmpRestrictionMode,_tmpCurrentState,_tmpAllowedDurationMinutes,_tmpBlockedDurationMinutes,_tmpModeABlockMinutes,_tmpModeAAllowMinutes,_tmpModeBAllowMinutes,_tmpModeBBlockMinutes,_tmpAllowedStartMillis,_tmpAllowedDeadlineMillis,_tmpAllowedStartElapsedRealtime,_tmpCooldownStartMillis,_tmpCooldownDeadlineMillis,_tmpCooldownStartElapsedRealtime,_tmpLastLaunchAttemptMillis,_tmpLastAccessGrantMillis,_tmpRestorePolicy,_tmpCycleDurationMinutes,_tmpCycleStartMillis,_tmpCycleStartElapsedRealtime,_tmpBlockedDeadlineMillis,_tmpBlockedStartElapsedRealtime,_tmpDurationSeconds,_tmpWindowStartMillis,_tmpWindowStartElapsedRealtime,_tmpWindowExpiryMillis);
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
