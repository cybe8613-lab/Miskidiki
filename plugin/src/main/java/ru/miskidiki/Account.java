package ru.miskidiki;

import java.util.UUID;

public final class Account {
    public final UUID uuid;
    public volatile String name;
    public volatile long balance;

    public Account(UUID uuid, String name, long balance) {
        this.uuid = uuid;
        this.name = name;
        this.balance = balance;
    }
}
