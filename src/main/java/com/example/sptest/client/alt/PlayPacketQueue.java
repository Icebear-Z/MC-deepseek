package com.example.sptest.client.alt;

import java.util.ArrayDeque;
import java.util.function.Consumer;

final class PlayPacketQueue {
   private final Consumer<Runnable> executor;
   private final Consumer<Throwable> onFailure;
   private final ArrayDeque<Runnable> pending = new ArrayDeque<>();
   private boolean scheduled;
   private boolean closed;

   PlayPacketQueue(Consumer<Runnable> executor) {
      this(executor, failure -> {
         throw new IllegalStateException("Packet queue failed", failure);
      });
   }

   PlayPacketQueue(Consumer<Runnable> executor, Consumer<Throwable> onFailure) {
      this.executor = executor;
      this.onFailure = onFailure;
   }

   synchronized void play(Runnable action) {
      this.enqueue(action);
   }

   synchronized void barrier(Runnable action) {
      this.enqueue(action);
   }

   private void enqueue(Runnable action) {
      if (!this.closed) {
         this.pending.addLast(action);
         if (!this.scheduled) {
            this.scheduled = true;
            this.executor.accept(this::drain);
         }
      }
   }

   synchronized boolean isIdle() {
      return !this.scheduled && this.pending.isEmpty();
   }

   synchronized void close() {
      this.closed = true;
      this.pending.clear();
   }

   private void drain() {
      while (true) {
         Runnable action;
         synchronized (this) {
            if (this.closed || (action = this.pending.pollFirst()) == null) {
               this.scheduled = false;
               return;
            }
         }

         try {
            action.run();
         } catch (Throwable var6) {
            this.close();
            synchronized (this) {
               this.scheduled = false;
            }

            this.onFailure.accept(var6);
            return;
         }
      }
   }
}
