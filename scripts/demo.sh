#!/bin/bash
# Demo script for Event-Driven Order Saga
# Usage: ./scripts/demo.sh [scenario]
# Scenarios: success, out-of-stock, payment-declined, idempotency, kafka-failure

set -euo pipefail

ORDER_SERVICE_URL="${ORDER_SERVICE_URL:-http://localhost:8081}"
INVENTORY_SERVICE_URL="${INVENTORY_SERVICE_URL:-http://localhost:8082}"
PAYMENT_SERVICE_URL="${PAYMENT_SERVICE_URL:-http://localhost:8083}"
KAFKA_BOOTSTRAP="${KAFKA_BOOTSTRAP:-localhost:9092}"

# Colors for output
RED='\033[0;31m'
GREEN='\033[0;32m'
YELLOW='\033[1;33m'
BLUE='\033[0;34m'
NC='\033[0m' # No Color

log_info() {
    echo -e "${BLUE}[INFO]${NC} $1"
}

log_success() {
    echo -e "${GREEN}[SUCCESS]${NC} $1"
}

log_warning() {
    echo -e "${YELLOW}[WARNING]${NC} $1"
}

log_error() {
    echo -e "${RED}[ERROR]${NC} $1"
}

wait_for_service() {
    local url=$1
    local name=$2
    local max_attempts=30
    local attempt=1

    log_info "Waiting for $name at $url..."
    while [ $attempt -le $max_attempts ]; do
        if curl -s -f "$url/actuator/health" > /dev/null 2>&1; then
            log_success "$name is ready"
            return 0
        fi
        echo -n "."
        sleep 2
        attempt=$((attempt + 1))
    done
    log_error "$name failed to start after $max_attempts attempts"
    return 1
}

check_kafka() {
    log_info "Checking Kafka connectivity..."
    if docker exec saga-kafka /opt/kafka/bin/kafka-broker-api-versions.sh --bootstrap-server localhost:9092 > /dev/null 2>&1; then
        log_success "Kafka is ready"
        return 0
    else
        log_error "Kafka is not ready"
        return 1
    fi
}

create_order() {
    local customer_id=$1
    local sku=$2
    local quantity=$3
    local unit_price=$4
    local idempotency_key=$5

    local payload=$(cat <<EOF
{
  "customerId": "$customer_id",
  "items": [
    {"sku": "$sku", "quantity": $quantity, "unitPrice": $unit_price}
  ]
}
EOF
)

    if [ -n "$idempotency_key" ]; then
        curl -s -X POST "$ORDER_SERVICE_URL/api/orders" \
            -H "Content-Type: application/json" \
            -H "Idempotency-Key: $idempotency_key" \
            -d "$payload"
    else
        curl -s -X POST "$ORDER_SERVICE_URL/api/orders" \
            -H "Content-Type: application/json" \
            -d "$payload"
    fi
}

get_order() {
    local order_id=$1
    curl -s "$ORDER_SERVICE_URL/api/orders/$order_id"
}

poll_order_status() {
    local order_id=$1
    local expected_status=$2
    local timeout=${3:-60}
    local interval=2
    local elapsed=0

    log_info "Polling order $order_id for status $expected_status (timeout: ${timeout}s)..."

    while [ $elapsed -lt $timeout ]; do
        local response=$(get_order "$order_id")
        local status=$(echo "$response" | jq -r '.status // empty')

        if [ "$status" = "$expected_status" ]; then
            log_success "Order $order_id reached status $expected_status"
            echo "$response" | jq .
            return 0
        elif [ "$status" = "CANCELLED" ] && [ "$expected_status" != "CANCELLED" ]; then
            log_error "Order $order_id was cancelled unexpectedly"
            echo "$response" | jq .
            return 1
        fi

        sleep $interval
        elapsed=$((elapsed + interval))
        echo -n "."
    done

    log_error "Timeout waiting for order $order_id to reach status $expected_status"
    get_order "$order_id" | jq .
    return 1
}

# Scenario 1: Successful order flow
scenario_success() {
    log_info "=== SCENARIO: Successful Order Flow ==="

    local response=$(create_order "customer-success" "SKU-001" 2 29.99 "demo-success-$(date +%s)")
    local order_id=$(echo "$response" | jq -r '.orderId // empty')

    if [ -z "$order_id" ]; then
        log_error "Failed to create order"
        echo "$response" | jq .
        return 1
    fi

    log_success "Order created: $order_id"
    echo "$response" | jq .

    poll_order_status "$order_id" "CONFIRMED" 60
}

# Scenario 2: Out of stock
scenario_out_of_stock() {
    log_info "=== SCENARIO: Out of Stock ==="

    local response=$(create_order "customer-oos" "OUT_OF_STOCK" 1 99.99 "demo-oos-$(date +%s)")
    local order_id=$(echo "$response" | jq -r '.orderId // empty')

    if [ -z "$order_id" ]; then
        log_error "Failed to create order"
        echo "$response" | jq .
        return 1
    fi

    log_success "Order created: $order_id"
    echo "$response" | jq .

    poll_order_status "$order_id" "CANCELLED" 30
}

# Scenario 3: Payment declined
scenario_payment_declined() {
    log_info "=== SCENARIO: Payment Declined (compensation) ==="

    local response=$(create_order "DECLINED" "SKU-002" 1 49.99 "demo-declined-$(date +%s)")
    local order_id=$(echo "$response" | jq -r '.orderId // empty')

    if [ -z "$order_id" ]; then
        log_error "Failed to create order"
        echo "$response" | jq .
        return 1
    fi

    log_success "Order created: $order_id"
    echo "$response" | jq .

    poll_order_status "$order_id" "CANCELLED" 30
}

# Scenario 4: Idempotency test
scenario_idempotency() {
    log_info "=== SCENARIO: Idempotency Test ==="

    local idempotency_key="demo-idempotency-$(date +%s)"

    # First request
    local response1=$(create_order "customer-idem" "SKU-003" 1 19.99 "$idempotency_key")
    local order_id1=$(echo "$response1" | jq -r '.orderId // empty')

    log_info "First request:"
    echo "$response1" | jq .

    # Second request with same idempotency key
    local response2=$(create_order "customer-idem" "SKU-003" 1 19.99 "$idempotency_key")
    local order_id2=$(echo "$response2" | jq -r '.orderId // empty')

    log_info "Second request (same idempotency key):"
    echo "$response2" | jq .

    if [ "$order_id1" = "$order_id2" ] && [ -n "$order_id1" ]; then
        log_success "Idempotency works! Both requests returned same order: $order_id1"
        poll_order_status "$order_id1" "CONFIRMED" 60
    else
        log_error "Idempotency failed! Different order IDs: $order_id1 vs $order_id2"
        return 1
    fi
}

# Scenario 5: Kafka failure simulation
scenario_kafka_failure() {
    log_info "=== SCENARIO: Kafka Failure Simulation ==="
    log_warning "This scenario requires manual steps:"
    log_warning "1. Create an order"
    log_warning "2. Stop Kafka: docker stop saga-kafka"
    log_warning "3. Wait a few seconds"
    log_warning "4. Start Kafka: docker start saga-kafka"
    log_warning "5. Verify order eventually completes"

    local response=$(create_order "customer-kafka" "SKU-004" 1 39.99 "demo-kafka-$(date +%s)")
    local order_id=$(echo "$response" | jq -r '.orderId // empty')

    if [ -z "$order_id" ]; then
        log_error "Failed to create order"
        return 1
    fi

    log_success "Order created: $order_id"
    log_info "Now stop Kafka manually and restart it to test outbox delivery"
    log_info "Order ID to watch: $order_id"

    # Just return the order ID for manual testing
    echo "$order_id"
}

# Main
main() {
    local scenario="${1:-success}"

    log_info "Starting Event-Driven Order Saga Demo"
    log_info "Scenario: $scenario"

    # Check prerequisites
    wait_for_service "$ORDER_SERVICE_URL" "Order Service"
    wait_for_service "$INVENTORY_SERVICE_URL" "Inventory Service"
    wait_for_service "$PAYMENT_SERVICE_URL" "Payment Service"
    check_kafka

    case "$scenario" in
        success)
            scenario_success
            ;;
        out-of-stock)
            scenario_out_of_stock
            ;;
        payment-declined)
            scenario_payment_declined
            ;;
        idempotency)
            scenario_idempotency
            ;;
        kafka-failure)
            scenario_kafka_failure
            ;;
        *)
            log_error "Unknown scenario: $scenario"
            log_info "Available scenarios: success, out-of-stock, payment-declined, idempotency, kafka-failure"
            exit 1
            ;;
    esac

    log_success "Demo completed successfully!"
}

main "$@"