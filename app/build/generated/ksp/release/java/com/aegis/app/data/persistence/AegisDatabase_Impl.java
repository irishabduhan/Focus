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

  private volatile TemporaryAuthorizationDao _temporaryAuthorizationDao;

  private volatile AccessCycleDao _accessCycleDao;

  @Override
  @NonNull
  protected SupportSQLiteOpenHelper createOpenHelper(@NonNull final DatabaseConfiguration config) {
    final SupportSQLiteOpenHelper.Callback _openCallback = new RoomOpenHelper(config, new RoomOpenHelper.Delegate(7) {
      @Override
      public void createAllTables(@NonNull final SupportSQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `draft_schedules` (`packageName` TEXT NOT NULL, `appName` TEXT NOT NULL, `allowedWindowsJson` TEXT NOT NULL, `isSelected` INTEGER NOT NULL, `lastModified` INTEGER NOT NULL, PRIMARY KEY(`packageName`))");
        db.execSQL("CREATE TABLE IF NOT EXISTS `committed_schedules` (`packageName` TEXT NOT NULL, `appName` TEXT NOT NULL, `allowedWindowsJson` TEXT NOT NULL, `activationTimeMillis` INTEGER NOT NULL, `activationElapsedRealtime` INTEGER NOT NULL, `expiryTimeMillis` INTEGER NOT NULL, `lastValidatedElapsedRealtime` INTEGER NOT NULL, PRIMARY KEY(`packageName`))");
        db.execSQL("CREATE TABLE IF NOT EXISTS `commitment_state` (`id` INTEGER NOT NULL, `isActive` INTEGER NOT NULL, `activationTimeMillis` INTEGER NOT NULL, `activationElapsedRealtime` INTEGER NOT NULL, `expiryTimeMillis` INTEGER NOT NULL, `lastValidatedElapsedRealtime` INTEGER NOT NULL, PRIMARY KEY(`id`))");
        db.execSQL("CREATE TABLE IF NOT EXISTS `temporary_authorizations` (`id` INTEGER NOT NULL, `authorizationId` TEXT NOT NULL, `requestId` TEXT NOT NULL, `ownerUid` TEXT NOT NULL, `allowedPackagesJson` TEXT NOT NULL, `activatedAtMillis` INTEGER NOT NULL, `expiresAtMillis` INTEGER NOT NULL, `activationElapsedRealtime` INTEGER NOT NULL, `durationSeconds` INTEGER NOT NULL, PRIMARY KEY(`id`))");
        db.execSQL("CREATE TABLE IF NOT EXISTS `app_access_cycles` (`packageName` TEXT NOT NULL, `isEnabled` INTEGER NOT NULL, `restrictionMode` TEXT NOT NULL, `currentState` TEXT NOT NULL, `allowedDurationMinutes` INTEGER NOT NULL, `blockedDurationMinutes` INTEGER NOT NULL, `modeABlockMinutes` INTEGER NOT NULL, `modeAAllowMinutes` INTEGER NOT NULL, `modeBAllowMinutes` INTEGER NOT NULL, `modeBBlockMinutes` INTEGER NOT NULL, `allowedStartMillis` INTEGER NOT NULL, `allowedDeadlineMillis` INTEGER NOT NULL, `allowedStartElapsedRealtime` INTEGER NOT NULL, `cooldownStartMillis` INTEGER NOT NULL, `cooldownDeadlineMillis` INTEGER NOT NULL, `cooldownStartElapsedRealtime` INTEGER NOT NULL, `lastLaunchAttemptMillis` INTEGER NOT NULL, `lastAccessGrantMillis` INTEGER NOT NULL, `restorePolicy` TEXT NOT NULL, `cycleDurationMinutes` INTEGER NOT NULL, `cycleStartMillis` INTEGER NOT NULL, `cycleStartElapsedRealtime` INTEGER NOT NULL, `blockedDeadlineMillis` INTEGER NOT NULL, `blockedStartElapsedRealtime` INTEGER NOT NULL, `durationSeconds` INTEGER NOT NULL, `windowStartMillis` INTEGER NOT NULL, `windowStartElapsedRealtime` INTEGER NOT NULL, `windowExpiryMillis` INTEGER NOT NULL, PRIMARY KEY(`packageName`))");
        db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)");
        db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, 'd9375c871746853709fa4c4d509fa901')");
      }

      @Override
      public void dropAllTables(@NonNull final SupportSQLiteDatabase db) {
        db.execSQL("DROP TABLE IF EXISTS `draft_schedules`");
        db.execSQL("DROP TABLE IF EXISTS `committed_schedules`");
        db.execSQL("DROP TABLE IF EXISTS `commitment_state`");
        db.execSQL("DROP TABLE IF EXISTS `temporary_authorizations`");
        db.execSQL("DROP TABLE IF EXISTS `app_access_cycles`");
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
        final HashMap<String, TableInfo.Column> _columnsCommittedSchedules = new HashMap<String, TableInfo.Column>(7);
        _columnsCommittedSchedules.put("packageName", new TableInfo.Column("packageName", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsCommittedSchedules.put("appName", new TableInfo.Column("appName", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsCommittedSchedules.put("allowedWindowsJson", new TableInfo.Column("allowedWindowsJson", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsCommittedSchedules.put("activationTimeMillis", new TableInfo.Column("activationTimeMillis", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsCommittedSchedules.put("activationElapsedRealtime", new TableInfo.Column("activationElapsedRealtime", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsCommittedSchedules.put("expiryTimeMillis", new TableInfo.Column("expiryTimeMillis", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsCommittedSchedules.put("lastValidatedElapsedRealtime", new TableInfo.Column("lastValidatedElapsedRealtime", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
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
        final HashMap<String, TableInfo.Column> _columnsTemporaryAuthorizations = new HashMap<String, TableInfo.Column>(9);
        _columnsTemporaryAuthorizations.put("id", new TableInfo.Column("id", "INTEGER", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsTemporaryAuthorizations.put("authorizationId", new TableInfo.Column("authorizationId", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsTemporaryAuthorizations.put("requestId", new TableInfo.Column("requestId", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsTemporaryAuthorizations.put("ownerUid", new TableInfo.Column("ownerUid", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsTemporaryAuthorizations.put("allowedPackagesJson", new TableInfo.Column("allowedPackagesJson", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsTemporaryAuthorizations.put("activatedAtMillis", new TableInfo.Column("activatedAtMillis", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsTemporaryAuthorizations.put("expiresAtMillis", new TableInfo.Column("expiresAtMillis", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsTemporaryAuthorizations.put("activationElapsedRealtime", new TableInfo.Column("activationElapsedRealtime", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsTemporaryAuthorizations.put("durationSeconds", new TableInfo.Column("durationSeconds", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysTemporaryAuthorizations = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesTemporaryAuthorizations = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoTemporaryAuthorizations = new TableInfo("temporary_authorizations", _columnsTemporaryAuthorizations, _foreignKeysTemporaryAuthorizations, _indicesTemporaryAuthorizations);
        final TableInfo _existingTemporaryAuthorizations = TableInfo.read(db, "temporary_authorizations");
        if (!_infoTemporaryAuthorizations.equals(_existingTemporaryAuthorizations)) {
          return new RoomOpenHelper.ValidationResult(false, "temporary_authorizations(com.aegis.app.data.persistence.TemporaryAuthorizationEntity).\n"
                  + " Expected:\n" + _infoTemporaryAuthorizations + "\n"
                  + " Found:\n" + _existingTemporaryAuthorizations);
        }
        final HashMap<String, TableInfo.Column> _columnsAppAccessCycles = new HashMap<String, TableInfo.Column>(28);
        _columnsAppAccessCycles.put("packageName", new TableInfo.Column("packageName", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppAccessCycles.put("isEnabled", new TableInfo.Column("isEnabled", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppAccessCycles.put("restrictionMode", new TableInfo.Column("restrictionMode", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppAccessCycles.put("currentState", new TableInfo.Column("currentState", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppAccessCycles.put("allowedDurationMinutes", new TableInfo.Column("allowedDurationMinutes", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppAccessCycles.put("blockedDurationMinutes", new TableInfo.Column("blockedDurationMinutes", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppAccessCycles.put("modeABlockMinutes", new TableInfo.Column("modeABlockMinutes", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppAccessCycles.put("modeAAllowMinutes", new TableInfo.Column("modeAAllowMinutes", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppAccessCycles.put("modeBAllowMinutes", new TableInfo.Column("modeBAllowMinutes", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppAccessCycles.put("modeBBlockMinutes", new TableInfo.Column("modeBBlockMinutes", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppAccessCycles.put("allowedStartMillis", new TableInfo.Column("allowedStartMillis", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppAccessCycles.put("allowedDeadlineMillis", new TableInfo.Column("allowedDeadlineMillis", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppAccessCycles.put("allowedStartElapsedRealtime", new TableInfo.Column("allowedStartElapsedRealtime", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppAccessCycles.put("cooldownStartMillis", new TableInfo.Column("cooldownStartMillis", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppAccessCycles.put("cooldownDeadlineMillis", new TableInfo.Column("cooldownDeadlineMillis", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppAccessCycles.put("cooldownStartElapsedRealtime", new TableInfo.Column("cooldownStartElapsedRealtime", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppAccessCycles.put("lastLaunchAttemptMillis", new TableInfo.Column("lastLaunchAttemptMillis", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppAccessCycles.put("lastAccessGrantMillis", new TableInfo.Column("lastAccessGrantMillis", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppAccessCycles.put("restorePolicy", new TableInfo.Column("restorePolicy", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppAccessCycles.put("cycleDurationMinutes", new TableInfo.Column("cycleDurationMinutes", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppAccessCycles.put("cycleStartMillis", new TableInfo.Column("cycleStartMillis", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppAccessCycles.put("cycleStartElapsedRealtime", new TableInfo.Column("cycleStartElapsedRealtime", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppAccessCycles.put("blockedDeadlineMillis", new TableInfo.Column("blockedDeadlineMillis", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppAccessCycles.put("blockedStartElapsedRealtime", new TableInfo.Column("blockedStartElapsedRealtime", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppAccessCycles.put("durationSeconds", new TableInfo.Column("durationSeconds", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppAccessCycles.put("windowStartMillis", new TableInfo.Column("windowStartMillis", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppAccessCycles.put("windowStartElapsedRealtime", new TableInfo.Column("windowStartElapsedRealtime", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsAppAccessCycles.put("windowExpiryMillis", new TableInfo.Column("windowExpiryMillis", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysAppAccessCycles = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesAppAccessCycles = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoAppAccessCycles = new TableInfo("app_access_cycles", _columnsAppAccessCycles, _foreignKeysAppAccessCycles, _indicesAppAccessCycles);
        final TableInfo _existingAppAccessCycles = TableInfo.read(db, "app_access_cycles");
        if (!_infoAppAccessCycles.equals(_existingAppAccessCycles)) {
          return new RoomOpenHelper.ValidationResult(false, "app_access_cycles(com.aegis.app.data.persistence.AppAccessCycleEntity).\n"
                  + " Expected:\n" + _infoAppAccessCycles + "\n"
                  + " Found:\n" + _existingAppAccessCycles);
        }
        return new RoomOpenHelper.ValidationResult(true, null);
      }
    }, "d9375c871746853709fa4c4d509fa901", "96e092f945063b9b911ecd2190245ca9");
    final SupportSQLiteOpenHelper.Configuration _sqliteConfig = SupportSQLiteOpenHelper.Configuration.builder(config.context).name(config.name).callback(_openCallback).build();
    final SupportSQLiteOpenHelper _helper = config.sqliteOpenHelperFactory.create(_sqliteConfig);
    return _helper;
  }

  @Override
  @NonNull
  protected InvalidationTracker createInvalidationTracker() {
    final HashMap<String, String> _shadowTablesMap = new HashMap<String, String>(0);
    final HashMap<String, Set<String>> _viewTables = new HashMap<String, Set<String>>(0);
    return new InvalidationTracker(this, _shadowTablesMap, _viewTables, "draft_schedules","committed_schedules","commitment_state","temporary_authorizations","app_access_cycles");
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
      _db.execSQL("DELETE FROM `temporary_authorizations`");
      _db.execSQL("DELETE FROM `app_access_cycles`");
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
    _typeConvertersMap.put(TemporaryAuthorizationDao.class, TemporaryAuthorizationDao_Impl.getRequiredConverters());
    _typeConvertersMap.put(AccessCycleDao.class, AccessCycleDao_Impl.getRequiredConverters());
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

  @Override
  public TemporaryAuthorizationDao temporaryAuthorizationDao() {
    if (_temporaryAuthorizationDao != null) {
      return _temporaryAuthorizationDao;
    } else {
      synchronized(this) {
        if(_temporaryAuthorizationDao == null) {
          _temporaryAuthorizationDao = new TemporaryAuthorizationDao_Impl(this);
        }
        return _temporaryAuthorizationDao;
      }
    }
  }

  @Override
  public AccessCycleDao accessCycleDao() {
    if (_accessCycleDao != null) {
      return _accessCycleDao;
    } else {
      synchronized(this) {
        if(_accessCycleDao == null) {
          _accessCycleDao = new AccessCycleDao_Impl(this);
        }
        return _accessCycleDao;
      }
    }
  }
}
