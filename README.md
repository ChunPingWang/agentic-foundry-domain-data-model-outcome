# 產品銷售後端

> 本文件由 SDLC Agentic Platform 於**業務需求與技術需求皆經人工確認後**自動產出/更新(application type:JAVA_BACKEND);測試案例階段確認後會再補入技術層級測試情境。

## 1. 分析方法與流程

本專案的架構文件依循以下推導鏈,每一步的產物都是下一步的輸入:

```mermaid
flowchart LR
    A["業務需求 + 技術需求<br/>(人工確認)"] --> B["事件風暴分析<br/>Domain Event / Bounded Context"]
    B --> C["Context Mapping<br/>(上下游關係)"]
    C --> D["C4 Model<br/>(L1/L2/L3)"]
    D --> E["UML<br/>類別 / 循序(含 E2E) / 狀態圖"]
    E --> F["ER Diagram"]
    F --> G["測試案例<br/>Gherkin + 驗收要點"]
```

- **事件風暴**:從業務輸入(白板/看板/文件)辨識 domain event(領域中已發生的事實)、command(觸發動作)、actor、policy、外部系統,依便利貼顏色語彙分類、依空間分佈分群出 bounded context。
- **Context Mapping**:以事件流方向排出 context 間的上下游(U→D)關係,並標註與外部系統的整合點。
- **C4 / UML / ER**:由上述分析**機械式推導**——類別=aggregate、方法=command、循序=command→event(各 context 一張 + 跨 context **端對端 E2E** 一張)、狀態=事件序、ER=aggregate 與實體。

## 2. C4 Model

### L1 系統情境圖(System Context)

**說明**:系統與使用者、外部系統的邊界。

```mermaid
flowchart LR
    使用者["👤 使用者"] --> SYS
    SYS["🏢 產品銷售後端<br/>(本系統)"]
```

### L2 容器圖(Container)

**說明**:系統內部的可部署單元與資料流;採技術需求確認的三層式架構(Web/API → 應用服務 → 資料庫),外部系統經應用服務層整合。

```mermaid
flowchart TB
    subgraph 產品銷售後端["產品銷售後端"]
        WEB["Web / API 層<br/>REST Controller"]
        SVC["應用服務層<br/>Use Case / Domain Service"]
        DB[("資料庫<br/>PostgreSQL")]
        WEB --> SVC --> DB
    end
```

### L3 元件圖(Component)

**說明**:以實體為單位的 Controller/Service/Repository 元件。

```mermaid
flowchart LR
    SalesC["SalesController"] --> SalesS["SalesService"] --> SalesR["SalesRepository"]
    AccountC["AccountController"] --> AccountS["AccountService"] --> AccountR["AccountRepository"]
    InventoryC["InventoryController"] --> InventoryS["InventoryService"] --> InventoryR["InventoryRepository"]
```

## 3. UML

### 類別圖(Class Diagram)

**說明**:以實體為骨架的類別。

```mermaid
classDiagram
    class Sales {
        +String id
        +String name
        +create()
        +get()
    }
    class Account {
        +String id
        +String name
        +create()
        +get()
    }
    class Inventory {
        +String id
        +String name
        +create()
        +get()
    }
```

### 循序圖(Sequence Diagram)

**說明**:由事件風暴的 command→event 流逐一還原——actor 發出 command,服務落地後回應 domain event;🟪 policy 以備註標在對應服務上。各 context 一張,最後附**跨 context 的端對端 E2E 圖**。

```mermaid
sequenceDiagram
    actor 使用者
    participant SalesService
    participant DB
    使用者->>SalesService: 建立Sales
    SalesService->>DB: 寫入/查詢
    SalesService-->>使用者: 事件:Sales已建立
    使用者->>SalesService: 建立Account
    SalesService->>DB: 寫入/查詢
    SalesService-->>使用者: 事件:Account已建立
```

## 4. ER Diagram

**說明**:每個 aggregate 一張資料表(id/name/status/created_at 為通用欄位,細部欄位由開發階段依技術需求補齊);關聯依事件流方向建立。

```mermaid
erDiagram
    Sales ||--o{ Account : has
    Account ||--o{ Inventory : has
    Sales {
        string id PK
        string name
        string status
        datetime created_at
    }
    Account {
        string id PK
        string name
        string status
        datetime created_at
    }
    Inventory {
        string id PK
        string name
        string status
        datetime created_at
    }
```

## 5. 測試案例

**說明**:業務層級 Gherkin 出自業務需求文件,是驗收的**最高權威來源**;技術層級情境由測試案例階段從業務 Gherkin 展開(含邊界與負向情境);各 bounded context 的驗收要點由 domain event 反推(每個事件都應可驗證)。

### 業務層級 Gherkin(權威來源)
```gherkin
Feature: Product Stock Enquiry
  As a Consumer
  I want to query the available stock of a product
  So that I can make an informed purchase decision

  Background:
    Given the Sales service is available
    And the Inventory service is available

  Scenario: Successfully query stock for an available product
    Given the product "iPhone 17" has 50 units in stock
    When the Consumer queries the stock level of "iPhone 17"
    Then the Sales service returns a stock quantity of 50 for "iPhone 17"

  Scenario: Query stock for a product with zero stock
    Given the product "iPhone 17" has 0 units in stock
    When the Consumer queries the stock level of "iPhone 17"
    Then the Sales service returns a stock quantity of 0 for "iPhone 17"

  Scenario: Query stock when the Inventory service is unavailable
    Given the Inventory service is unavailable
    When the Consumer queries the stock level of "iPhone 17"
    Then the Sales service returns an error indicating the stock information is temporarily unavailable
```

```gherkin
Feature: Product Purchase
  As a Consumer
  I want to purchase a product using my credit card
  So that the product is paid for and allocated to me

  Background:
    Given the Sales service is available
    And the Account service is available
    And the Inventory service is available
    And the unit price of "iPhone 17" is TWD 30,000

  Scenario: Successfully purchase a single unit of iPhone 17
    Given the Consumer's credit card has sufficient credit
    And the product "iPhone 17" has 10 units in stock
    When the Consumer submits a purchase request for 1 unit of "iPhone 17"
    Then the Account service pre-authorises TWD 30,000 on the Consumer's credit card
    And the Inventory service confirms that 10 units are available, which is sufficient for 1 unit
    And the Account service charges TWD 30,000 to the Consumer's credit card
    And the Sales service returns a purchase success confirmation to the Consumer

  Scenario: Successfully purchase multiple units of iPhone 17
    Given the Consumer's credit card has sufficient credit
    And the product "iPhone 17" has 10 units in stock
    When the Consumer submits a purchase request for 3 units of "iPhone 17"
    Then the Account service pre-authorises TWD 90,000 on the Consumer's credit card
    And the Inventory service confirms that 10 units are available, which is sufficient for 3 units
    And the Account service charges TWD 90,000 to the Consumer's credit card
    And the Sales service returns a purchase success confirmation to the Consumer

  Scenario: Purchase fails due to insufficient stock
    Given the Consumer's credit card has sufficient credit
    And the product "iPhone 17" has 0 units in stock
    When the Consumer submits a purchase request for 1 unit of "iPhone 17"
    Then the Account service pre-authorises TWD 30,000 on the Consumer's credit card
    And the Inventory service reports that 0 units are available, which is insufficient for 1 unit
    And the Account service releases the pre-authorisation of TWD 30,000
    And the Sales service returns a purchase failure to the Consumer indicating insufficient stock

  Scenario: Purchase fails due to credit card pre-authorisation failure
    Given the Consumer's credit card has insufficient credit
    And the product "iPhone 17" has 10 units in stock
    When the Consumer submits a purchase request for 1 unit of "iPhone 17"
    Then the Account service fails to pre-authorise TWD 30,000 on the Consumer's credit card
    And the Sales service returns a purchase failure to the Consumer indicating payment pre-authorisation failed

  Scenario: Purchase fails due to credit card charge failure after stock confirmation
    Given the Consumer's credit card pre-authorisation succeeds for TWD 30,000
    And the product "iPhone 17" has 10 units in stock
    When the Consumer submits a purchase request for 1 unit of "iPhone 17"
    Then the Account service pre-authorises TWD 30,000 on the Consumer's credit card
    And the Inventory service confirms sufficient stock
    And the Account service fails to charge TWD 30,000 to the Consumer's credit card
    And the Account service releases the pre-authorisation of TWD 30,000
    And the Sales service returns a purchase failure to the Consumer indicating payment charge failed
```

```gherkin
Feature: Product Return
  As a Consumer
  I want to return a previously purchased product
  So that I receive a refund and the stock is restored

  Background:
    Given the Sales service is available
    And the Account service is available
    And the Inventory service is available
    And the unit price of "iPhone 17" is TWD 30,000

  Scenario: Successfully return a single unit of iPhone 17
    Given the Consumer has a valid prior purchase of 1 unit of "iPhone 17"
    When the Consumer submits a return request for 1 unit of "iPhone 17"
    Then the Account service refunds TWD 30,000 to the Consumer's credit card
    And the Inventory service increments the stock of "iPhone 17" by 1 unit
    And the Sales service returns a return success confirmation to the Consumer

  Scenario: Return fails due to refund failure
    Given the Consumer has a valid prior purchase of 1 unit of "iPhone 17"
    When the Consumer submits a return request for 1 unit of "iPhone 17"
    And the Account service fails to process the refund
    Then the Inventory service does not increment the stock of "iPhone 17"
    And the Sales service returns a return failure to the Consumer indicating refund failed
```

### 技術層級測試情境(出自測試案例階段)
- STOCK-H-01 — Successfully query stock for a product with available units
- STOCK-H-02 — Successfully query stock for a product with zero units
- STOCK-E-01 — Query stock for a product that does not exist in the catalogue
- STOCK-N-01 — Query stock when the Inventory service is unavailable
- STOCK-N-02 — Query stock when the Sales service is unavailable
- STOCK-N-03 — Query stock with an empty product name
- PURCH-H-01 — Successfully purchase a single unit of iPhone 17
- PURCH-H-02 — Successfully purchase multiple units of iPhone 17
- PURCH-E-01 — Purchase quantity exactly equals available stock
- PURCH-E-02 — Purchase quantity exceeds available stock by exactly one unit
- PURCH-E-03 — Pre-authorisation step is enforced before stock check
- PURCH-E-04 — Stock is not deducted when the charge step fails after stock confirmation
- PURCH-N-01 — Purchase fails because pre-authorisation is declined
- PURCH-N-02 — Purchase fails because stock is insufficient
- PURCH-N-03 — Purchase fails because the charge step is declined after stock confirmation
- PURCH-N-04 — Purchase request with zero quantity is rejected
- PURCH-N-05 — Purchase fails because the Account service is unavailable during pre-authorisation
- PURCH-N-06 — Purchase fails because the Inventory service is unavailable during stock check
- PURCH-N-07 — Purchase fails because the Account service is unavailable during the charge step
- RETN-H-01 — Successfully return a single previously purchased unit of iPhone 17
- RETN-N-01 — Return fails because the Account service declines the refund
- RETN-N-02 — Return fails because the Inventory service fails to increment stock
- RETN-N-03 — Return fails because the Account service is unavailable
- RETN-N-04 — Return fails because the Inventory service is unavailable
- RETN-N-05 — Return request with zero quantity is rejected

## 6. 建置與執行

產出的後端為三層式 Java(Controller / Service / Repository)+ 單元測試:

```bash
mvn test        # 完整建置 + 測試
```

離線驗證(無相依,只需 JDK):

```bash
javac -d out $(find src/main/java verify -name '*.java')
java -cp out com.example.app.Verification
```

## 7. 文件與產出物
- [業務需求](docs/business-req.md)(含事件風暴分析原文)
- [技術需求](docs/tech-req.md)
- [工項規劃 WBS](docs/wbs.md)
- [測試案例](docs/test-cases.md)
- [程式碼審查報告](docs/code-review.md)
- 原始碼:`src/`(Maven 專案)· 離線驗證:`verify/`
