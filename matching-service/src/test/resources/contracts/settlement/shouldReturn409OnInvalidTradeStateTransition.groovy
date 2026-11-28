import org.springframework.cloud.contract.spec.Contract

Contract.make {
    description "Matching Service returns 409 INVALID_STATE_TRANSITION when attempting to settle a CANCELLED trade"
    request {
        method PATCH()
        url "/api/matching/trades/22222222-2222-4222-8222-222222222222/status"
        headers {
            contentType(applicationJson())
            header("X-Internal-Token", "contract-test-internal-token")
        }
        body([
                tradeStatus: "SETTLED"
        ])
    }
    response {
        status CONFLICT()
        headers {
            contentType(applicationJson())
        }
        body([
                status : 409,
                error  : "INVALID_STATE_TRANSITION",
                path   : "/api/matching/trades/22222222-2222-4222-8222-222222222222/status"
        ])
    }
}
