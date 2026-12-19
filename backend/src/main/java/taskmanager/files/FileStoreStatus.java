package taskmanager.files;

/**
 * What the operation may see of the file store (TASK-133, DEC-163): how full the volume is. No content, no name and no
 * attachment; the operations module shows it and the monitoring endpoint reports it.
 */
public interface FileStoreStatus {
    /**
     * The volume of the file store at this moment.
     *
     * @param readable whether the volume could be read at all; a store that cannot be read is reported as critical
     * @param percentUsed how full the volume is as {@code df} shows it, rounded up to a whole percent; 100 when it cannot be read
     * @param usedBytes allocated bytes, 0 when the volume cannot be read
     * @param availableBytes bytes this process may still write, 0 when the volume cannot be read
     * @param refuseFromPercent from this share on, new uploads are refused with 507 ({@link #REFUSE_FROM_PERCENT})
     */
    record Capacity(boolean readable, int percentUsed, long usedBytes, long availableBytes, int refuseFromPercent) {
    }

    /** From this share of a used volume on, the application takes no new upload (rule 2 of TASK-133). */
    int REFUSE_FROM_PERCENT = 90;

    Capacity capacity();
}
