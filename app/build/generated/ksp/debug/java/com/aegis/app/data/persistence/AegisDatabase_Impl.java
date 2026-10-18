package com.aegis.app.data.persistence;

import androidx.annotation.NonNull;
import androidx.room.DatabaseConfiguration;
import androidx.room.InvalidationTracker;
import androidx.room.RoomDatabase;
import androidx.room.RoomOpenHelper;
import androidx.room.migration.AutoMigrationSpec;
import androidx.room.migration.Migration;
import androidx.room.util.DBUtil;
import androidx.room.util.TableInfo;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.sqlite.db.SupportSQLiteOpenHelper;
import java.lang.Class;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.processing.Generated;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class AegisDatabase_Impl extends AegisDatabase {
  private volatile DraftScheduleDao _draftScheduleDao;

  private volatile CommittedScheduleDao _committedScheduleDao;

  private volatile CommitmentStateDao _commitmentStateDao;

  @Override
  @NonNull
  protected SupportSQLiteOpenHelper createOpenHelper(@NonNull final DatabaseConfiguration config) {
    final SupportSQLiteOpenHelper.Callback _openCallback = new RoomOpenHelper(config, new RoomOpenHelper.Delegate(1) {
      @Override
      public void createAllTables(@NonNull final SupportSQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `draft_schedules` (`packageName` TEXT NOT NULL, `appName` TEXT NOT NULL, `allowedWindowsJson` TEXT NOT NULL, `isSelected` INTEGER NOT NULL, `lastModified` INTEGER NOT NULL, PRIMARY KEY(`packageName`))");
        db.execSQL("CREATE TABLE IF NOT EXISTS `committed_schedules` (`packageName` TEXT NOT NULL, `appName` TEXT NOT NULL, `allowedWindowsJson` TEXT NOT NULL, PRIMARY KEY(`packageName`))");
        db.execSQL("CREATE TABLE IF NOT EXISTS `commitment_state` (`id` INTEGER NOT NULL, `isActive` INTEGER NOT NULL, `activationTimeMillis` INTEGER NOT NULL, `activationElapsedRealtime` INTEGER NOT NULL, `expiryTimeMillis` INTEGER NOT NULL, `lastValidatedElapsedRealtime` INTEGER NOT NULL, PRIMARY KEY(`id`))");
        db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)");
        db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'f6df125a82ec686b415dff475e44ce53')");
      }

      @Override
      public void dropAllTables(@NonNull final SupportSQLiteDatabase db) {
        db.execSQL("DROP TABLE IF EXISTS `draft_schedules`");
        db.execSQL("DROP TABLE IF EXISTS `committed_schedules`");
        db.execSQL("DROP TABLE IF EXISTS `commitment_state`");
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onDestructiveMigration(db);
          }
        }
      }

      @Override
      public void onCreate(@NonNull final SupportSQLiteDatabase db) {
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onCreate(db);
          }
        }
      }

      @Override
      public void onOpen(@NonNull final SupportSQLiteDatabase db) {
        mDatabase = db;
        internalInitInvalidationTracker(db);
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onOpen(db);
          }
        }
      }

      @Override
      public void onPreMigrate(@NonNull final SupportSQLiteDatabase db) {
        DBUtil.dropFtsSyncTriggers(db);
      }

      @Override
      public void onPostMigrate(@NonNull final SupportSQLiteDatabase db) {
      }

      @Override
      @NonNull
      public RoomOpenHelper.ValidationResult onValidateSchema(
          @NonNull final SupportSQLiteDatabase db) {
        final HashMap<String, TableInfo.Column> _columnsDraftSchedules = new HashMap<String, TableInfo.Column>(5);
        _columnsDraftSchedules.put("packageName", new TableInfo.Column("packageName", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsDraftSchedules.put("appName", new TableInfo.Column("appName", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsDraftSchedules.put("allowedWindowsJson", new TableInfo.Column("allowedWindowsJson", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsDraftSchedules.put("isSelected", new TableInfo.Column("isSelected", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsDraftSchedules.put("lastModified", new TableInfo.Column("lastModified", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysDraftSchedules = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesDraftSchedules = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoDraftSchedules = new TableInfo("draft_schedules", _columnsDraftSchedules, _foreignKeysDraftSchedules, _indicesDraftSchedules);
        final TableInfo _existingDraftSchedules = TableInfo.read(db, "draft_schedules");
        if (!_infoDraftSchedules.equals(_existingDraftSchedules)) {
          return new RoomOpenHelper.ValidationResult(false, "draft_schedules(com.aegis.app.data.persistence.DraftScheduleEntity).\n"
                  + " Expected:\n" + _infoDraftSchedules + "\n"
                  + " Found:\n" + _existingDraftSchedules);
        }
        final HashMap<String, TableInfo.Column> _columnsCommittedSchedules = new HashMap<String, TableInfo.Column>(3);
        _columnsCommittedSchedules.put("packageName", new TableInfo.Column("packageName", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsCommittedSchedules.put("appName", new TableInfo.Column("appName", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsCommittedSchedules.put("allowedWindowsJson", new TableInfo.Column("allowedWindowsJson", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysCommittedSchedules = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesCommittedSchedules = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoCommittedSchedules = new TableInfo("committed_schedules", _columnsCommittedSchedules, _foreignKeysCommittedSchedules, _indicesCommittedSchedules);
        final TableInfo _existingCommittedSchedules = TableInfo.read(db, "committed_schedules");
        if (!_infoCommittedSchedules.equals(_existingCommittedSchedules)) {
          return new RoomOpenHelper.ValidationResult(false, "committed_schedules(com.aegis.app.data.persistence.CommittedScheduleEntity).\n"
                  + " Expected:\n" + _infoCommittedSchedules + "\n"
                  + " Found:\n" + _existingCommittedSchedules);
        }
        final HashMap<String, TableInfo.Column> _columnsCommitmentState = new HashMap<String, TableInfo.Column>(6);
        _columnsCommitmentState.put("id", new TableInfo.Column("id", "INTEGER", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsCommitmentState.put("isActive", new TableInfo.Column("isActive", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsCommitmentState.put("activationTimeMillis", new TableInfo.Column("activationTimeMillis", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsCommitmentState.put("activationElapsedRealtime", new TableInfo.Column("activationElapsedRealtime", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsCommitmentState.put("expiryTimeMillis", new TableInfo.Column("expiryTimeMillis", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsCommitmentState.put("lastValidatedElapsedRealtime", new TableInfo.Column("lastValidatedElapsedRealtime", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysCommitmentState = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesCommitmentState = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoCommitmentState = new TableInfo("commitment_state", _columnsCommitmentState, _foreignKeysCommitmentState, _indicesCommitmentState);
        final TableInfo _existingCommitmentState = TableInfo.read(db, "commitment_state");
        if (!_infoCommitmentState.equals(_existingCommitmentState)) {
          return new RoomOpenHelper.ValidationResult(false, "commitment_state(com.aegis.app.data.persistence.CommitmentStateEntity).\n"
                  + " Expected:\n" + _infoCommitmentState + "\n"
                  + " Found:\n" + _existingCommitmentState);
        }
        return new RoomOpenHelper.ValidationResult(true, null);
      }
    }, "f6df125a82ec686b415dff475e44ce53", "3868e27ff8821f8edb20fb052574eb1a");
    final SupportSQLiteOpenHelper.Configuration _sqliteConfig = SupportSQLiteOpenHelper.Configuration.builder(config.context).name(config.name).callback(_openCallback).build();
    final SupportSQLiteOpenHelper _helper = config.sqliteOpenHelperFactory.create(_sqliteConfig);
    return _helper;
  }

  @Override
  @NonNull
  protected InvalidationTracker createInvalidationTracker() {
    final HashMap<String, String> _shadowTablesMap = new HashMap<String, String>(0);
    final HashMap<String, Set<String>> _viewTables = new HashMap<String, Set<String>>(0);
    return new InvalidationTracker(this, _shadowTablesMap, _viewTables, "draft_schedules","committed_schedules","commitment_state");
  }

  @Override
  public void clearAllTables() {
    super.assertNotMainThread();
    final SupportSQLiteDatabase _db = super.getOpenHelper().getWritableDatabase();
    try {
      super.beginTransaction();
      _db.execSQL("DELETE FROM `draft_schedules`");
      _db.execSQL("DELETE FROM `committed_schedules`");
      _db.execSQL("DELETE FROM `commitment_state`");
      super.setTransactionSuccessful();
    } finally {
      super.endTransaction();
      _db.query("PRAGMA wal_checkpoint(FULL)").close();
      if (!_db.inTransaction()) {
        _db.execSQL("VACUUM");
      }
    }
  }

  @Override
  @NonNull
  protected Map<Class<?>, List<Class<?>>> getRequiredTypeConverters() {
    final HashMap<Class<?>, List<Class<?>>> _typeConvertersMap = new HashMap<Class<?>, List<Class<?>>>();
    _typeConvertersMap.put(DraftScheduleDao.class, DraftScheduleDao_Impl.getRequiredConverters());
    _typeConvertersMap.put(CommittedScheduleDao.class, CommittedScheduleDao_Impl.getRequiredConverters());
    _typeConvertersMap.put(CommitmentStateDao.class, CommitmentStateDao_Impl.getRequiredConverters());
    return _typeConvertersMap;
  }

  @Override
  @NonNull
  public Set<Class<? extends AutoMigrationSpec>> getRequiredAutoMigrationSpecs() {
    final HashSet<Class<? extends AutoMigrationSpec>> _autoMigrationSpecsSet = new HashSet<Class<? extends AutoMigrationSpec>>();
    return _autoMigrationSpecsSet;
  }

  @Override
  @NonNull
  public List<Migration> getAutoMigrations(
      @NonNull final Map<Class<? extends AutoMigrationSpec>, AutoMigrationSpec> autoMigrationSpecs) {
    final List<Migration> _autoMigrations = new ArrayList<Migration>();
    return _autoMigrations;
  }

  @Override
  public DraftScheduleDao draftScheduleDao() {
    if (_draftScheduleDao != null) {
      return _draftScheduleDao;
    } else {
      synchronized(this) {
        if(_draftScheduleDao == null) {
          _draftScheduleDao = new DraftScheduleDao_Impl(this);
        }
        return _draftScheduleDao;
      }
    }
  }

  @Override
  public CommittedScheduleDao committedScheduleDao() {
    if (_committedScheduleDao != null) {
      return _committedScheduleDao;
    } else {
      synchronized(this) {
        if(_committedScheduleDao == null) {
          _committedScheduleDao = new CommittedScheduleDao_Impl(this);
        }
        return _committedScheduleDao;
      }
    }
  }

  @Override
  public CommitmentStateDao commitmentStateDao() {
    if (_commitmentStateDao != null) {
      return _commitmentStateDao;
    } else {
      synchronized(this) {
        if(_commitmentStateDao == null) {
          _commitmentStateDao = new CommitmentStateDao_Impl(this);
        }
        return _commitmentStateDao;
      }
    }
  }
}
