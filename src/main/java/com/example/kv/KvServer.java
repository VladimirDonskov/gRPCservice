package com.example.kv;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.tarantool.driver.api.TarantoolClient;
import io.tarantool.driver.api.TarantoolClientFactory;
import io.tarantool.driver.api.TarantoolResult;
import io.tarantool.driver.api.tuple.TarantoolTuple;
import io.tarantool.driver.auth.SimpleTarantoolCredentials;
public class KvServer {
    public static void main(String[] args) throws Exception {
        String host = System.getenv("TARANTOOL_HOST");
        if (host == null || host.isBlank()) {
            host = "localhost";
        }
        String user = System.getenv("TARANTOOL_USER");
        if (user == null || user.isBlank()) {
            user = "admin";
        }
        String password = System.getenv("TARANTOOL_PASSWORD");
        if (password == null || password.isBlank()) {
            password = "secret";
        }
        int tarantoolPort = 3301;
        String tarantoolPortText = System.getenv("TARANTOOL_PORT");
        if (tarantoolPortText != null && !tarantoolPortText.isBlank()) {
            tarantoolPort = Integer.parseInt(tarantoolPortText);
        }
        int grpcPort = 50051;
        String grpcPortText = System.getenv("GRPC_PORT");
        if (grpcPortText != null && !grpcPortText.isBlank()) {
            grpcPort = Integer.parseInt(grpcPortText);
        }
        TarantoolClient<TarantoolTuple, TarantoolResult<TarantoolTuple>> client =
                TarantoolClientFactory.createClient().withAddress(host, tarantoolPort).withCredentials(new SimpleTarantoolCredentials(user, password)).build();
        Server server = ServerBuilder.forPort(grpcPort).addService(new KvServiceImpl(client)).build();
        server.start();
        System.out.println("Server started on port " + grpcPort);
        server.awaitTermination();
    }
}