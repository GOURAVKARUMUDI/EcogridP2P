import org.springframework.cloud.contract.spec.Contract

Contract.make {
    description "Matching Service returns 404 TRADE_NOT_FOUND for unknown tradeId"
    request {
        method GET()
        url "/api/matching/trades/99999999-9999-4999-8999-999999999999"
        headers {
            header("X-Internal-Token", "contract-test-internal-token")
        }
    }
    response {
        status NOT_FOUND()
        headers {
            contentType(applicationJson())
        }
        body([
                status : 404,
                error  : "TRADE_NOT_FOUND",
                path   : "/api/matching/trades/99999999-9999-4999-8999-999999999999"
        ])
    }
}
