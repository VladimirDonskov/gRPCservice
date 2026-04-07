package com.example.kv;

import com.example.kv.proto.*;
import com.google.protobuf.ByteString;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import io.tarantool.driver.api.TarantoolClient;
import io.tarantool.driver.api.TarantoolResult;
import io.tarantool.driver.api.conditions.Conditions;
import io.tarantool.driver.api.space.TarantoolSpaceOperations;
import io.tarantool.driver.api.tuple.DefaultTarantoolTupleFactory;
import io.tarantool.driver.api.tuple.TarantoolTuple;
import io.tarantool.driver.api.tuple.TarantoolTupleFactory;
import io.tarantool.driver.mappers.factories.DefaultMessagePackMapperFactory;

import java.util.List;

public class KvServiceImpl extends KvServiceGrpc.KvServiceImplBase {
    private final TarantoolClient<TarantoolTuple, TarantoolResult<TarantoolTuple>> client;
    private final TarantoolTupleFactory tupleFactory;

    public KvServiceImpl(TarantoolClient<TarantoolTuple, TarantoolResult<TarantoolTuple>> client) {
        this.client = client;
        this.tupleFactory = new DefaultTarantoolTupleFactory(DefaultMessagePackMapperFactory.getInstance().defaultComplexTypesMapper());
    }

    private TarantoolSpaceOperations<TarantoolTuple, TarantoolResult<TarantoolTuple>> space() {
        return client.space("KV");
    }

    @Override
    public void put(PutRequest request, StreamObserver<PutResponse> responseObserver) {
        try {
            byte[] value = null;
            if (!request.getValueIsNull()) {
                value = request.getValue().toByteArray();
            }

            TarantoolTuple tuple = tupleFactory.create(List.of(request.getKey(), value));
            space().replace(tuple).get();

            responseObserver.onNext(PutResponse.newBuilder().build());
            responseObserver.onCompleted();
        } catch (Exception e) {
            responseObserver.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void get(GetRequest request, StreamObserver<GetResponse> responseObserver) {
        try {
            TarantoolResult<TarantoolTuple> result = space().select(Conditions.indexEquals("primary", List.of(request.getKey()))).get();
            GetResponse.Builder response = GetResponse.newBuilder();
            if (result.isEmpty()) {
                response.setFound(false);
            } else {
                response.setFound(true);
                byte[] value = result.get(0).getByteArray(1);
                if (value == null) {
                    response.setValueIsNull(true);
                } else {
                    response.setValue(ByteString.copyFrom(value));
                }
            }

            responseObserver.onNext(response.build());
            responseObserver.onCompleted();
        } catch (Exception e) {
            responseObserver.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void delete(DeleteRequest request, StreamObserver<DeleteResponse> responseObserver) {
        try {
            space().delete(Conditions.indexEquals("primary", List.of(request.getKey()))).get();
            responseObserver.onNext(DeleteResponse.newBuilder().build());
            responseObserver.onCompleted();
        } catch (Exception e) {
            responseObserver.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void range(RangeRequest request, StreamObserver<RangeEntry> responseObserver) {
        try {
            TarantoolResult<TarantoolTuple> result = client.callForTarantoolResult(
                            "kv_range_page",
                            List.of(request.getKeySince(), request.getKeyTo(), 1000000),
                            client.getConfig().getMessagePackMapper()
                    ).get();

            for (TarantoolTuple tuple : result) {
                RangeEntry.Builder entry = RangeEntry.newBuilder();
                entry.setKey(tuple.getString(0));

                byte[] value = tuple.getByteArray(1);
                if (value == null) {
                    entry.setValueIsNull(true);
                } else {
                    entry.setValue(ByteString.copyFrom(value));
                }

                responseObserver.onNext(entry.build());
            }

            responseObserver.onCompleted();
        } catch (Exception e) {
            responseObserver.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }

    @Override
    public void count(CountRequest request, StreamObserver<CountResponse> responseObserver) {
        try {
            List<Object> result = client.callForSingleResult("box.space.KV:len", client.getConfig().getMessagePackMapper()).get();
            long count = ((Number) result.get(0)).longValue();
            responseObserver.onNext(CountResponse.newBuilder().setCount(count).build());
            responseObserver.onCompleted();
        } catch (Exception e) {
            responseObserver.onError(Status.INTERNAL.withDescription(e.getMessage()).asRuntimeException());
        }
    }
}
