class Job {
    final int id;
    final long millis;                // how long the job sleeps
    String status = "PENDING";        // PENDING, RUNNING, DONE
    String worker;                    // who has it (null = nobody)
    long submitted, started, finished;

    Job(int id, long millis) {
        this.id = id;
        this.millis = millis;
        this.submitted = System.currentTimeMillis();
    }
}
