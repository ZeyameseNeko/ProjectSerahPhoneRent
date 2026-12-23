package com.projectserahpisorent.launcher.db;

@kotlin.Metadata(mv = {1, 9, 0}, k = 1, xi = 48, d1 = {"\u00004\n\u0002\u0018\u0002\n\u0002\u0010\u0000\n\u0000\n\u0002\u0010\b\n\u0000\n\u0002\u0010\t\n\u0002\b\u0003\n\u0002\u0010 \n\u0002\u0018\u0002\n\u0002\b\u0002\n\u0002\u0010\u0002\n\u0002\b\u0002\n\u0002\u0018\u0002\n\u0002\b\b\bg\u0018\u00002\u00020\u0001J\u001e\u0010\u0002\u001a\u00020\u00032\u0006\u0010\u0004\u001a\u00020\u00052\u0006\u0010\u0006\u001a\u00020\u0005H\u00a7@\u00a2\u0006\u0002\u0010\u0007J\u001c\u0010\b\u001a\b\u0012\u0004\u0012\u00020\n0\t2\u0006\u0010\u0004\u001a\u00020\u0005H\u00a7@\u00a2\u0006\u0002\u0010\u000bJ\u000e\u0010\f\u001a\u00020\rH\u00a7@\u00a2\u0006\u0002\u0010\u000eJ\u0014\u0010\u000f\u001a\b\u0012\u0004\u0012\u00020\u00100\tH\u00a7@\u00a2\u0006\u0002\u0010\u000eJ\u0014\u0010\u0011\u001a\b\u0012\u0004\u0012\u00020\u00100\tH\u00a7@\u00a2\u0006\u0002\u0010\u000eJ\u0016\u0010\u0012\u001a\u00020\u00052\u0006\u0010\u0013\u001a\u00020\u0010H\u00a7@\u00a2\u0006\u0002\u0010\u0014J\u0016\u0010\u0015\u001a\u00020\r2\u0006\u0010\u0016\u001a\u00020\u0005H\u00a7@\u00a2\u0006\u0002\u0010\u000bJ\u001e\u0010\u0017\u001a\u00020\u00032\u0006\u0010\u0004\u001a\u00020\u00052\u0006\u0010\u0006\u001a\u00020\u0005H\u00a7@\u00a2\u0006\u0002\u0010\u0007\u00a8\u0006\u0018"}, d2 = {"Lcom/projectserahpisorent/launcher/db/TransactionDao;", "", "countBetween", "", "from", "", "to", "(JJLkotlin/coroutines/Continuation;)Ljava/lang/Object;", "dailyBreakdown", "", "Lcom/projectserahpisorent/launcher/db/DayBucket;", "(JLkotlin/coroutines/Continuation;)Ljava/lang/Object;", "deleteAll", "", "(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "getAll", "Lcom/projectserahpisorent/launcher/db/TransactionEntity;", "getUnsynced", "insert", "tx", "(Lcom/projectserahpisorent/launcher/db/TransactionEntity;Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", "markSynced", "id", "sumBetween", "app_debug"})
@androidx.room.Dao()
public abstract interface TransactionDao {
    
    @androidx.room.Insert()
    @org.jetbrains.annotations.Nullable()
    public abstract java.lang.Object insert(@org.jetbrains.annotations.NotNull()
    com.projectserahpisorent.launcher.db.TransactionEntity tx, @org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super java.lang.Long> $completion);
    
    @androidx.room.Query(value = "SELECT * FROM transactions ORDER BY timestamp DESC")
    @org.jetbrains.annotations.Nullable()
    public abstract java.lang.Object getAll(@org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super java.util.List<com.projectserahpisorent.launcher.db.TransactionEntity>> $completion);
    
    @androidx.room.Query(value = "SELECT COALESCE(SUM(amountPeso), 0) FROM transactions WHERE timestamp >= :from AND timestamp <= :to")
    @org.jetbrains.annotations.Nullable()
    public abstract java.lang.Object sumBetween(long from, long to, @org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super java.lang.Integer> $completion);
    
    @androidx.room.Query(value = "SELECT COUNT(*) FROM transactions WHERE timestamp >= :from AND timestamp <= :to")
    @org.jetbrains.annotations.Nullable()
    public abstract java.lang.Object countBetween(long from, long to, @org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super java.lang.Integer> $completion);
    
    @androidx.room.Query(value = "\n        SELECT \n            (timestamp / 86400000) * 86400000 AS dayBucket,\n            SUM(amountPeso) AS totalPeso,\n            COUNT(*) AS sessionCount\n        FROM transactions \n        WHERE timestamp >= :from\n        GROUP BY dayBucket\n        ORDER BY dayBucket ASC\n    ")
    @org.jetbrains.annotations.Nullable()
    public abstract java.lang.Object dailyBreakdown(long from, @org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super java.util.List<com.projectserahpisorent.launcher.db.DayBucket>> $completion);
    
    @androidx.room.Query(value = "SELECT * FROM transactions WHERE synced = 0 ORDER BY timestamp ASC")
    @org.jetbrains.annotations.Nullable()
    public abstract java.lang.Object getUnsynced(@org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super java.util.List<com.projectserahpisorent.launcher.db.TransactionEntity>> $completion);
    
    @androidx.room.Query(value = "UPDATE transactions SET synced = 1 WHERE id = :id")
    @org.jetbrains.annotations.Nullable()
    public abstract java.lang.Object markSynced(long id, @org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super kotlin.Unit> $completion);
    
    @androidx.room.Query(value = "DELETE FROM transactions")
    @org.jetbrains.annotations.Nullable()
    public abstract java.lang.Object deleteAll(@org.jetbrains.annotations.NotNull()
    kotlin.coroutines.Continuation<? super kotlin.Unit> $completion);
}