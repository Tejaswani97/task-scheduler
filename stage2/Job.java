class Job {
    final int id;
    final long millis;

    String status = "PENDING";
    String worker;

    long submitted;
    long started;
    long finished;

    Job(int id, long millis) {
        this.id = id;
        this.millis = millis;
        this.submitted = System.currentTimeMillis();
    }
}

