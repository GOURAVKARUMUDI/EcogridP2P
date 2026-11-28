import org.springframework.cloud.contract.spec.Contract

Contract.make {
    description "Matching Service rejects external end-user callers attempting to mark a trade SETTLED with 403"
    request {
        method PATCH()
        url "/api/matching/trades/11111111-1111-4111-8111-111111111111/status"
        headers {
            contentType(applicationJson())
            header("Authorization", value(consumer("Bearer stub-buyer-jwt"), producer(execute("buyerBearerToken()"))))
        }
        body([
                tradeStatus: "SETTLED"
        ])
    }
    response {
        status FORBIDDEN()
        headers {
            contentType(applicationJson())
        }
        body([
                status : 403,
                error  : "ACCESS_DENIED",
                path   : "/api/matching/trades/11111111-1111-4111-8111-111111111111/status"
        ])
    }
}
