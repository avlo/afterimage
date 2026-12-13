package com.prosilion.afterimage.service;

import com.prosilion.nostr.user.PublicKey;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;
import java.util.function.Supplier;

public final class RecipientUpdateLock {
  private final ConcurrentHashMap<String, Entry> entries = new ConcurrentHashMap<>();

  public <T> T withRecipient(PublicKey recipient, Supplier<T> update) {
    String key = recipient.toHexString();
    Entry entry = entries.compute(key, (ignored, current) -> {
      Entry retained = current == null ? new Entry() : current;
      retained.users++;
      return retained;
    });

    entry.lock.lock();
    try {
      return update.get();
    } finally {
      entry.lock.unlock();
      // Waiters retain the entry too, so no second lock can be created for this key.
      entries.compute(key, (ignored, current) -> --current.users == 0 ? null : current);
    }
  }

  private static final class Entry {
    private final ReentrantLock lock = new ReentrantLock();
    private int users;
  }
}
