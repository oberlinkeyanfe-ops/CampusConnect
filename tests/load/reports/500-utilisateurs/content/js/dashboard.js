/*
   Licensed to the Apache Software Foundation (ASF) under one or more
   contributor license agreements.  See the NOTICE file distributed with
   this work for additional information regarding copyright ownership.
   The ASF licenses this file to You under the Apache License, Version 2.0
   (the "License"); you may not use this file except in compliance with
   the License.  You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

   Unless required by applicable law or agreed to in writing, software
   distributed under the License is distributed on an "AS IS" BASIS,
   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
   See the License for the specific language governing permissions and
   limitations under the License.
*/
var showControllersOnly = false;
var seriesFilter = "";
var filtersOnlySampleSeries = true;

/*
 * Add header in statistics table to group metrics by category
 * format
 *
 */
function summaryTableHeader(header) {
    var newRow = header.insertRow(-1);
    newRow.className = "tablesorter-no-sort";
    var cell = document.createElement('th');
    cell.setAttribute("data-sorter", false);
    cell.colSpan = 1;
    cell.innerHTML = "Requests";
    newRow.appendChild(cell);

    cell = document.createElement('th');
    cell.setAttribute("data-sorter", false);
    cell.colSpan = 3;
    cell.innerHTML = "Executions";
    newRow.appendChild(cell);

    cell = document.createElement('th');
    cell.setAttribute("data-sorter", false);
    cell.colSpan = 7;
    cell.innerHTML = "Response Times (ms)";
    newRow.appendChild(cell);

    cell = document.createElement('th');
    cell.setAttribute("data-sorter", false);
    cell.colSpan = 1;
    cell.innerHTML = "Throughput";
    newRow.appendChild(cell);

    cell = document.createElement('th');
    cell.setAttribute("data-sorter", false);
    cell.colSpan = 2;
    cell.innerHTML = "Network (KB/sec)";
    newRow.appendChild(cell);
}

/*
 * Populates the table identified by id parameter with the specified data and
 * format
 *
 */
function createTable(table, info, formatter, defaultSorts, seriesIndex, headerCreator) {
    var tableRef = table[0];

    // Create header and populate it with data.titles array
    var header = tableRef.createTHead();

    // Call callback is available
    if(headerCreator) {
        headerCreator(header);
    }

    var newRow = header.insertRow(-1);
    for (var index = 0; index < info.titles.length; index++) {
        var cell = document.createElement('th');
        cell.innerHTML = info.titles[index];
        newRow.appendChild(cell);
    }

    var tBody;

    // Create overall body if defined
    if(info.overall){
        tBody = document.createElement('tbody');
        tBody.className = "tablesorter-no-sort";
        tableRef.appendChild(tBody);
        var newRow = tBody.insertRow(-1);
        var data = info.overall.data;
        for(var index=0;index < data.length; index++){
            var cell = newRow.insertCell(-1);
            cell.innerHTML = formatter ? formatter(index, data[index]): data[index];
        }
    }

    // Create regular body
    tBody = document.createElement('tbody');
    tableRef.appendChild(tBody);

    var regexp;
    if(seriesFilter) {
        regexp = new RegExp(seriesFilter, 'i');
    }
    // Populate body with data.items array
    for(var index=0; index < info.items.length; index++){
        var item = info.items[index];
        if((!regexp || filtersOnlySampleSeries && !info.supportsControllersDiscrimination || regexp.test(item.data[seriesIndex]))
                &&
                (!showControllersOnly || !info.supportsControllersDiscrimination || item.isController)){
            if(item.data.length > 0) {
                var newRow = tBody.insertRow(-1);
                for(var col=0; col < item.data.length; col++){
                    var cell = newRow.insertCell(-1);
                    cell.innerHTML = formatter ? formatter(col, item.data[col]) : item.data[col];
                }
            }
        }
    }

    // Add support of columns sort
    table.tablesorter({sortList : defaultSorts});
}

$(document).ready(function() {

    // Customize table sorter default options
    $.extend( $.tablesorter.defaults, {
        theme: 'blue',
        cssInfoBlock: "tablesorter-no-sort",
        widthFixed: true,
        widgets: ['zebra']
    });

    var data = {"OkPercent": 100.0, "KoPercent": 0.0};
    var dataset = [
        {
            "label" : "FAIL",
            "data" : data.KoPercent,
            "color" : "#FF6347"
        },
        {
            "label" : "PASS",
            "data" : data.OkPercent,
            "color" : "#9ACD32"
        }];
    $.plot($("#flot-requests-summary"), dataset, {
        series : {
            pie : {
                show : true,
                radius : 1,
                label : {
                    show : true,
                    radius : 3 / 4,
                    formatter : function(label, series) {
                        return '<div style="font-size:8pt;text-align:center;padding:2px;color:white;">'
                            + label
                            + '<br/>'
                            + Math.round10(series.percent, -2)
                            + '%</div>';
                    },
                    background : {
                        opacity : 0.5,
                        color : '#000'
                    }
                }
            }
        },
        legend : {
            show : true
        }
    });

    // Creates APDEX table
    createTable($("#apdexTable"), {"supportsControllersDiscrimination": true, "overall": {"data": [0.6022764227642277, 500, 1500, "Total"], "isController": false}, "titles": ["Apdex", "T (Toleration threshold)", "F (Frustration threshold)", "Label"], "items": [{"data": [0.8666666666666667, 500, 1500, "01 Jeton enseignant"], "isController": false}, {"data": [0.5251851851851852, 500, 1500, "08 Ma maturité CMM"], "isController": false}, {"data": [0.67, 500, 1500, "09 Référentiel CMM"], "isController": false}, {"data": [0.5692592592592592, 500, 1500, "06 Jeton étudiant"], "isController": false}, {"data": [0.6466666666666666, 500, 1500, "03 Statistiques"], "isController": false}, {"data": [0.6, 500, 1500, "02 Liste des étudiants"], "isController": false}, {"data": [0.6633333333333333, 500, 1500, "04 Fiche étudiant"], "isController": false}, {"data": [0.55, 500, 1500, "05 Profil CMM"], "isController": false}, {"data": [0.6096296296296296, 500, 1500, "07 Mon profil"], "isController": false}]}, function(index, item){
        switch(index){
            case 0:
                item = item.toFixed(3);
                break;
            case 1:
            case 2:
                item = formatDuration(item);
                break;
        }
        return item;
    }, [[0, 0]], 3);

    // Create statistics table
    createTable($("#statisticsTable"), {"supportsControllersDiscrimination": true, "overall": {"data": ["Total", 6150, 0, 0.0, 865.5469918699198, 3, 5166, 742.0, 1830.0, 2173.0, 2914.0, 225.56390977443607, 655.9469486406565, 81.64463655327343], "isController": false}, "titles": ["Label", "#Samples", "FAIL", "Error %", "Average", "Min", "Max", "Median", "90th pct", "95th pct", "99th pct", "Transactions/s", "Received", "Sent"], "items": [{"data": ["01 Jeton enseignant", 150, 0, 0.0, 294.64, 5, 1046, 135.0, 791.1000000000001, 906.6499999999999, 1027.6400000000003, 5.6081055819344225, 4.792082406438105, 1.287016417729091], "isController": false}, {"data": ["08 Ma maturité CMM", 1350, 0, 0.0, 1064.4111111111104, 17, 5166, 954.5, 2052.8, 2482.1500000000015, 3331.98, 49.95004995004995, 336.3822231009731, 25.024996704684202], "isController": false}, {"data": ["09 Référentiel CMM", 1350, 0, 0.0, 709.3488888888883, 3, 3588, 567.5, 1657.7000000000003, 1911.2000000000007, 2636.7000000000003, 50.21947771743174, 163.75276962744587, 8.484345356558292], "isController": false}, {"data": ["06 Jeton étudiant", 1350, 0, 0.0, 922.4814814814808, 21, 3896, 803.5, 1876.8000000000002, 2182.45, 2889.5200000000004, 49.66156562683931, 43.46676669870144, 11.396941330378164], "isController": false}, {"data": ["03 Statistiques", 150, 0, 0.0, 758.0799999999997, 26, 2936, 662.0, 1584.3, 2139.0999999999963, 2909.9900000000007, 5.679451743591685, 2.262906554087312, 2.7953551550490325], "isController": false}, {"data": ["02 Liste des étudiants", 150, 0, 0.0, 881.0333333333335, 45, 3785, 758.0, 1897.2000000000005, 2306.15, 3308.6600000000085, 5.628095452498875, 28.71757689385412, 2.819543913214768], "isController": false}, {"data": ["04 Fiche étudiant", 150, 0, 0.0, 707.3000000000002, 7, 2725, 570.5, 1763.9, 1893.05, 2411.350000000006, 5.73767356462533, 4.2416200082239985, 2.9977103096431166], "isController": false}, {"data": ["05 Profil CMM", 150, 0, 0.0, 968.633333333334, 18, 3216, 946.0, 1804.7, 2197.2999999999993, 3024.7500000000036, 5.7608111222060066, 44.01619748060527, 3.0323019481142945], "isController": false}, {"data": ["07 Mon profil", 1350, 0, 0.0, 845.7296296296305, 18, 3867, 710.0, 1786.0, 2076.45, 2730.7000000000003, 49.911268855368235, 36.93751617494824, 24.81060146545031], "isController": false}]}, function(index, item){
        switch(index){
            // Errors pct
            case 3:
                item = item.toFixed(2) + '%';
                break;
            // Mean
            case 4:
            // Mean
            case 7:
            // Median
            case 8:
            // Percentile 1
            case 9:
            // Percentile 2
            case 10:
            // Percentile 3
            case 11:
            // Throughput
            case 12:
            // Kbytes/s
            case 13:
            // Sent Kbytes/s
                item = item.toFixed(2);
                break;
        }
        return item;
    }, [[0, 0]], 0, summaryTableHeader);

    // Create error table
    createTable($("#errorsTable"), {"supportsControllersDiscrimination": false, "titles": ["Type of error", "Number of errors", "% in errors", "% in all samples"], "items": []}, function(index, item){
        switch(index){
            case 2:
            case 3:
                item = item.toFixed(2) + '%';
                break;
        }
        return item;
    }, [[1, 1]]);

        // Create top5 errors by sampler
    createTable($("#top5ErrorsBySamplerTable"), {"supportsControllersDiscrimination": false, "overall": {"data": ["Total", 6150, 0, "", "", "", "", "", "", "", "", "", ""], "isController": false}, "titles": ["Sample", "#Samples", "#Errors", "Error", "#Errors", "Error", "#Errors", "Error", "#Errors", "Error", "#Errors", "Error", "#Errors"], "items": [{"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}, {"data": [], "isController": false}]}, function(index, item){
        return item;
    }, [[0, 0]], 0);

});
