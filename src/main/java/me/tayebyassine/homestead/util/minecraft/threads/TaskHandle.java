package me.tayebyassine.homestead.util.minecraft.threads;

import org.bukkit.scheduler.BukkitTask;

/* Handle for a scheduled task. */
public final class TaskHandle {

    private final Object task;

    /**
     * Wraps a {@link BukkitTask} or a Folia {@link io.papermc.paper.threadedregions.scheduler.ScheduledTask}.
     *
     * @param task Task to run.
     */
    public TaskHandle(Object task) {
        this.task = task;
    }

    /* Cancels the task. */
    public void cancel() {
        if (task instanceof BukkitTask) {
            ((BukkitTask) task).cancel();
        } else if (task instanceof io.papermc.paper.threadedregions.scheduler.ScheduledTask) {
            ((io.papermc.paper.threadedregions.scheduler.ScheduledTask) task).cancel();
        }
    }

    /* Checks whether the event is cancelled. */
    public boolean isCancelled() {
        if (task instanceof BukkitTask) {
            return ((BukkitTask) task).isCancelled();
        } else if (task instanceof io.papermc.paper.threadedregions.scheduler.ScheduledTask scheduledTask) {
            return scheduledTask.isCancelled();
        }
        return false;
    }

    /* Returns the underlying task. */
    public Object getRaw() {
        return task;
    }
}