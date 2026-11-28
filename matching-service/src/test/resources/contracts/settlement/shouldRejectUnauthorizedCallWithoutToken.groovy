import org.springframework.cloud.contract.spec.Contract

Contract.make {
    description "Matching Service rejects unauthenticated requests without JWT or X-Internal-Token with 401"
    priority 5
    request {
        method GET()
        url "/api/matching/trades/11111111-1111-4111-8111-111111111111"
    }
    response {
        status UNAUTHORIZED()
        headers {
            contentType(applicationJson())
        }
        body([
                status : 401,
                error  : "AUTH_HEADER_MISSING",
                path   : "/api/matching/trades/11111111-1111-4111-8111-111111111111"
        ])
    }
}
