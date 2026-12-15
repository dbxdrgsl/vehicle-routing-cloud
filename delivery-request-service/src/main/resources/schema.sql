CREATE TABLE IF NOT EXISTS delivery_requests (
 id UUID PRIMARY KEY, customer_id BIGINT NOT NULL, quantity INTEGER NOT NULL CHECK(quantity > 0),
 notes VARCHAR(1000), submitted_at TIMESTAMP WITH TIME ZONE NOT NULL
);
