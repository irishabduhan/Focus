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
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import javax.annotation.processing.Generated;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import kotlinx.coroutines.flow.Flow;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class TemporaryAuthorizationDao_Impl implements TemporaryAuthorizationDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<TemporaryAuthorizationEntity> __insertionAdapterOfTemporaryAuthorizationEntity;

  private final SharedSQLiteStatement __preparedStmtOfClear;

  public TemporaryAuthorizationDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfTemporaryAuthorizationEntity = new EntityInsertionAdapter<TemporaryAuthorizationEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR REPLACE INTO `temporary_authorizations` (`id`,`authorizationId`,`requestId`,`ownerUid`,`allowedPackagesJson`,`activatedAtMillis`,`expiresAtMillis`,`activationElapsedRealtime`,`durationSeconds`) VALUES (?,?,?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final TemporaryAuthorizationEntity entity) {
        statement.bindLong(1, entity.getId());
        statement.bindString(2, entity.getAuthorizationId());
        statement.bindString(3, entity.getRequestId());
        statement.bindString(4, entity.getOwnerUid());
        statement.bindString(5, entity.getAllowedPackagesJson());
        statement.bindLong(6, entity.getActivatedAtMillis());
        statement.bindLong(7, entity.getExpiresAtMillis());
        statement.bindLong(8, entity.getActivationElapsedRealtime());
        statement.bindLong(9, entity.getDurationSeconds());
      }
    };
    this.__preparedStmtOfClear = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM temporary_authorizations";
        return _query;
      }
    };
  }

  @Override
  public Object insertOrUpdate(final TemporaryAuthorizationEntity auth,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfTemporaryAuthorizationEntity.insert(auth);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object clear(final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfClear.acquire();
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
          __preparedStmtOfClear.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Flow<TemporaryAuthorizationEntity> getAuthorization() {
    final String _sql = "SELECT * FROM temporary_authorizations WHERE id = 1";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"temporary_authorizations"}, new Callable<TemporaryAuthorizationEntity>() {
      @Override
      @Nullable
      public TemporaryAuthorizationEntity call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfAuthorizationId = CursorUtil.getColumnIndexOrThrow(_cursor, "authorizationId");
          final int _cursorIndexOfRequestId = CursorUtil.getColumnIndexOrThrow(_cursor, "requestId");
          final int _cursorIndexOfOwnerUid = CursorUtil.getColumnIndexOrThrow(_cursor, "ownerUid");
          final int _cursorIndexOfAllowedPackagesJson = CursorUtil.getColumnIndexOrThrow(_cursor, "allowedPackagesJson");
          final int _cursorIndexOfActivatedAtMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "activatedAtMillis");
          final int _cursorIndexOfExpiresAtMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "expiresAtMillis");
          final int _cursorIndexOfActivationElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "activationElapsedRealtime");
          final int _cursorIndexOfDurationSeconds = CursorUtil.getColumnIndexOrThrow(_cursor, "durationSeconds");
          final TemporaryAuthorizationEntity _result;
          if (_cursor.moveToFirst()) {
            final int _tmpId;
            _tmpId = _cursor.getInt(_cursorIndexOfId);
            final String _tmpAuthorizationId;
            _tmpAuthorizationId = _cursor.getString(_cursorIndexOfAuthorizationId);
            final String _tmpRequestId;
            _tmpRequestId = _cursor.getString(_cursorIndexOfRequestId);
            final String _tmpOwnerUid;
            _tmpOwnerUid = _cursor.getString(_cursorIndexOfOwnerUid);
            final String _tmpAllowedPackagesJson;
            _tmpAllowedPackagesJson = _cursor.getString(_cursorIndexOfAllowedPackagesJson);
            final long _tmpActivatedAtMillis;
            _tmpActivatedAtMillis = _cursor.getLong(_cursorIndexOfActivatedAtMillis);
            final long _tmpExpiresAtMillis;
            _tmpExpiresAtMillis = _cursor.getLong(_cursorIndexOfExpiresAtMillis);
            final long _tmpActivationElapsedRealtime;
            _tmpActivationElapsedRealtime = _cursor.getLong(_cursorIndexOfActivationElapsedRealtime);
            final long _tmpDurationSeconds;
            _tmpDurationSeconds = _cursor.getLong(_cursorIndexOfDurationSeconds);
            _result = new TemporaryAuthorizationEntity(_tmpId,_tmpAuthorizationId,_tmpRequestId,_tmpOwnerUid,_tmpAllowedPackagesJson,_tmpActivatedAtMillis,_tmpExpiresAtMillis,_tmpActivationElapsedRealtime,_tmpDurationSeconds);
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
  public Object getAuthorizationOnce(
      final Continuation<? super TemporaryAuthorizationEntity> $completion) {
    final String _sql = "SELECT * FROM temporary_authorizations WHERE id = 1";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<TemporaryAuthorizationEntity>() {
      @Override
      @Nullable
      public TemporaryAuthorizationEntity call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfAuthorizationId = CursorUtil.getColumnIndexOrThrow(_cursor, "authorizationId");
          final int _cursorIndexOfRequestId = CursorUtil.getColumnIndexOrThrow(_cursor, "requestId");
          final int _cursorIndexOfOwnerUid = CursorUtil.getColumnIndexOrThrow(_cursor, "ownerUid");
          final int _cursorIndexOfAllowedPackagesJson = CursorUtil.getColumnIndexOrThrow(_cursor, "allowedPackagesJson");
          final int _cursorIndexOfActivatedAtMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "activatedAtMillis");
          final int _cursorIndexOfExpiresAtMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "expiresAtMillis");
          final int _cursorIndexOfActivationElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "activationElapsedRealtime");
          final int _cursorIndexOfDurationSeconds = CursorUtil.getColumnIndexOrThrow(_cursor, "durationSeconds");
          final TemporaryAuthorizationEntity _result;
          if (_cursor.moveToFirst()) {
            final int _tmpId;
            _tmpId = _cursor.getInt(_cursorIndexOfId);
            final String _tmpAuthorizationId;
            _tmpAuthorizationId = _cursor.getString(_cursorIndexOfAuthorizationId);
            final String _tmpRequestId;
            _tmpRequestId = _cursor.getString(_cursorIndexOfRequestId);
            final String _tmpOwnerUid;
            _tmpOwnerUid = _cursor.getString(_cursorIndexOfOwnerUid);
            final String _tmpAllowedPackagesJson;
            _tmpAllowedPackagesJson = _cursor.getString(_cursorIndexOfAllowedPackagesJson);
            final long _tmpActivatedAtMillis;
            _tmpActivatedAtMillis = _cursor.getLong(_cursorIndexOfActivatedAtMillis);
            final long _tmpExpiresAtMillis;
            _tmpExpiresAtMillis = _cursor.getLong(_cursorIndexOfExpiresAtMillis);
            final long _tmpActivationElapsedRealtime;
            _tmpActivationElapsedRealtime = _cursor.getLong(_cursorIndexOfActivationElapsedRealtime);
            final long _tmpDurationSeconds;
            _tmpDurationSeconds = _cursor.getLong(_cursorIndexOfDurationSeconds);
            _result = new TemporaryAuthorizationEntity(_tmpId,_tmpAuthorizationId,_tmpRequestId,_tmpOwnerUid,_tmpAllowedPackagesJson,_tmpActivatedAtMillis,_tmpExpiresAtMillis,_tmpActivationElapsedRealtime,_tmpDurationSeconds);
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
