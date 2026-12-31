package com.apextrade.api;

/** Entry point: {@code java -jar apex-api.jar [port]}. Binds to loopback only. */
public final class ApexApiMain {
    private ApexApiMain() {}

    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        ApiServer server = new ApiServer(ApexEngine.create(42L), port);
        server.start(1000);
        System.out.println("ApexTrade API listening on http://127.0.0.1:" + server.port());
        Runtime.getRuntime().addShutdownHook(new Thread(server::stop));
        Thread.currentThread().join();
    }
}
