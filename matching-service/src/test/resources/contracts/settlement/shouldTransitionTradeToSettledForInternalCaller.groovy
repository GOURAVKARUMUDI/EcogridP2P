import org.springframework.cloud.contract.spec.Contract

Contract.make {
    description "Settlement Service outbox marks trade SETTLED via PATCH /api/matching/trades/{id}/status"
    request {
        method PATCH()
        url "/api/matching/trades/11111111-1111-4111-8111-111111111111/status"
        headers {
            contentType(applicationJson())
            header("X-Internal-Token", "contract-test-internal-token")
        }
        body([
                tradeStatus: "SETTLED"
        ])
    }
    response {
        status OK()
        headers {
            contentType(applicationJson())
        }
        body([
                tradeId    : "11111111-1111-4111-8111-111111111111",
                tradeStatus: "SETTLED"
        ])
    }
}
