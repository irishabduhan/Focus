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
public final class CommitmentStateDao_Impl implements CommitmentStateDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<CommitmentStateEntity> __insertionAdapterOfCommitmentStateEntity;

  private final SharedSQLiteStatement __preparedStmtOfClear;

  public CommitmentStateDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfCommitmentStateEntity = new EntityInsertionAdapter<CommitmentStateEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR REPLACE INTO `commitment_state` (`id`,`isActive`,`activationTimeMillis`,`activationElapsedRealtime`,`expiryTimeMillis`,`lastValidatedElapsedRealtime`) VALUES (?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final CommitmentStateEntity entity) {
        statement.bindLong(1, entity.getId());
        final int _tmp = entity.isActive() ? 1 : 0;
        statement.bindLong(2, _tmp);
        statement.bindLong(3, entity.getActivationTimeMillis());
        statement.bindLong(4, entity.getActivationElapsedRealtime());
        statement.bindLong(5, entity.getExpiryTimeMillis());
        statement.bindLong(6, entity.getLastValidatedElapsedRealtime());
      }
    };
    this.__preparedStmtOfClear = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM commitment_state";
        return _query;
      }
    };
  }

  @Override
  public Object insertOrUpdate(final CommitmentStateEntity state,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfCommitmentStateEntity.insert(state);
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
  public Flow<CommitmentStateEntity> getCommitmentState() {
    final String _sql = "SELECT * FROM commitment_state WHERE id = 1";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"commitment_state"}, new Callable<CommitmentStateEntity>() {
      @Override
      @Nullable
      public CommitmentStateEntity call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfIsActive = CursorUtil.getColumnIndexOrThrow(_cursor, "isActive");
          final int _cursorIndexOfActivationTimeMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "activationTimeMillis");
          final int _cursorIndexOfActivationElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "activationElapsedRealtime");
          final int _cursorIndexOfExpiryTimeMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "expiryTimeMillis");
          final int _cursorIndexOfLastValidatedElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "lastValidatedElapsedRealtime");
          final CommitmentStateEntity _result;
          if (_cursor.moveToFirst()) {
            final int _tmpId;
            _tmpId = _cursor.getInt(_cursorIndexOfId);
            final boolean _tmpIsActive;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfIsActive);
            _tmpIsActive = _tmp != 0;
            final long _tmpActivationTimeMillis;
            _tmpActivationTimeMillis = _cursor.getLong(_cursorIndexOfActivationTimeMillis);
            final long _tmpActivationElapsedRealtime;
            _tmpActivationElapsedRealtime = _cursor.getLong(_cursorIndexOfActivationElapsedRealtime);
            final long _tmpExpiryTimeMillis;
            _tmpExpiryTimeMillis = _cursor.getLong(_cursorIndexOfExpiryTimeMillis);
            final long _tmpLastValidatedElapsedRealtime;
            _tmpLastValidatedElapsedRealtime = _cursor.getLong(_cursorIndexOfLastValidatedElapsedRealtime);
            _result = new CommitmentStateEntity(_tmpId,_tmpIsActive,_tmpActivationTimeMillis,_tmpActivationElapsedRealtime,_tmpExpiryTimeMillis,_tmpLastValidatedElapsedRealtime);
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
  public Object getCommitmentStateOnce(
      final Continuation<? super CommitmentStateEntity> $completion) {
    final String _sql = "SELECT * FROM commitment_state WHERE id = 1";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<CommitmentStateEntity>() {
      @Override
      @Nullable
      public CommitmentStateEntity call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfIsActive = CursorUtil.getColumnIndexOrThrow(_cursor, "isActive");
          final int _cursorIndexOfActivationTimeMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "activationTimeMillis");
          final int _cursorIndexOfActivationElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "activationElapsedRealtime");
          final int _cursorIndexOfExpiryTimeMillis = CursorUtil.getColumnIndexOrThrow(_cursor, "expiryTimeMillis");
          final int _cursorIndexOfLastValidatedElapsedRealtime = CursorUtil.getColumnIndexOrThrow(_cursor, "lastValidatedElapsedRealtime");
          final CommitmentStateEntity _result;
          if (_cursor.moveToFirst()) {
            final int _tmpId;
            _tmpId = _cursor.getInt(_cursorIndexOfId);
            final boolean _tmpIsActive;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfIsActive);
            _tmpIsActive = _tmp != 0;
            final long _tmpActivationTimeMillis;
            _tmpActivationTimeMillis = _cursor.getLong(_cursorIndexOfActivationTimeMillis);
            final long _tmpActivationElapsedRealtime;
            _tmpActivationElapsedRealtime = _cursor.getLong(_cursorIndexOfActivationElapsedRealtime);
            final long _tmpExpiryTimeMillis;
            _tmpExpiryTimeMillis = _cursor.getLong(_cursorIndexOfExpiryTimeMillis);
            final long _tmpLastValidatedElapsedRealtime;
            _tmpLastValidatedElapsedRealtime = _cursor.getLong(_cursorIndexOfLastValidatedElapsedRealtime);
            _result = new CommitmentStateEntity(_tmpId,_tmpIsActive,_tmpActivationTimeMillis,_tmpActivationElapsedRealtime,_tmpExpiryTimeMillis,_tmpLastValidatedElapsedRealtime);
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
